package com.worksphere.secretary.conversation.domain.action.impl;

import com.worksphere.secretary.conversation.domain.action.Action;
import com.worksphere.secretary.conversation.domain.action.ActionContext;
import com.worksphere.secretary.conversation.domain.action.ActionResult;
import com.worksphere.secretary.conversation.domain.model.ConversationSlot;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.integration.domain.calendar.AvailabilityResult;
import com.worksphere.secretary.integration.domain.calendar.CalendarIntegration;
import com.worksphere.secretary.tenant.application.TenantService;
import com.worksphere.secretary.tenant.domain.ServiceDefinition;
import com.worksphere.secretary.tenant.domain.TenantConfiguration;
import com.worksphere.secretary.tenant.infrastructure.persistence.ServiceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Action for checking availability in the calendar.
 * <p>
 * This action queries the calendar integration to check if a requested
 * time slot is available for booking. It considers:
 * - Existing calendar events
 * - Business hours (if configured)
 * - Service duration
 * <p>
 * Required slots:
 * - datetime_iso: The requested date and time in ISO format
 */
public class CheckAvailabilityAction implements Action<AvailabilityResult> {

    private static final Logger logger = LoggerFactory.getLogger(CheckAvailabilityAction.class);
    private static final String ACTION_NAME = "CHECK_AVAILABILITY";

    // Default duration for availability check if not specified
    private static final int DEFAULT_DURATION_MINUTES = 60;

    private final CalendarIntegration calendarIntegration;
    private final ServiceRepository serviceRepository;
    private final TenantService tenantService;

    public CheckAvailabilityAction(
            CalendarIntegration calendarIntegration,
            ServiceRepository serviceRepository,
            TenantService tenantService
    ) {
        this.calendarIntegration = Objects.requireNonNull(
            calendarIntegration,
            "CalendarIntegration cannot be null"
        );
        this.serviceRepository = Objects.requireNonNull(
            serviceRepository,
            "ServiceRepository cannot be null"
        );
        this.tenantService = Objects.requireNonNull(
            tenantService,
            "TenantService cannot be null"
        );
    }

    @Override
    public String getName() {
        return ACTION_NAME;
    }

    @Override
    public ActionResult<AvailabilityResult> execute(ActionContext context) {
        logger.info("Executing availability check for tenant: {}", context.tenantId());

        try {
            // Extract datetime from slots
            LocalDateTime requestedDateTime = context.slots().getDateTimeISO().orElse(null);
            if (requestedDateTime == null) {
                logger.warn("No datetime found in slots for availability check");
                return ActionResult.failure("Please provide a date and time to check availability");
            }

            ZoneId tenantZone = tenantService.findById(context.tenantId())
                .map(TenantConfiguration::getTimezone)
                .orElse(ZoneId.systemDefault());

            // Get service duration if specified, otherwise use default
            int durationMinutes = extractDuration(context.slots(), context.tenantId().value());

            // Create the requested TimeSlot
            com.worksphere.secretary.integration.domain.calendar.TimeSlot requestedSlot =
                new com.worksphere.secretary.integration.domain.calendar.TimeSlot(
                    requestedDateTime.atZone(tenantZone).toInstant(),
                    requestedDateTime.plusMinutes(durationMinutes).atZone(tenantZone).toInstant()
                );

            // Convert to Instant for calendar integration
            Instant startTime = requestedDateTime.atZone(tenantZone).toInstant();
            Instant endTime = startTime.plus(durationMinutes, ChronoUnit.MINUTES);

            logger.debug("Checking availability for {} to {} (duration: {} min)",
                startTime, endTime, durationMinutes);

            // Check availability via calendar integration
            Result<AvailabilityResult> availabilityResult = calendarIntegration.checkAvailability(
                context.tenantId(),
                startTime,
                endTime
            );

            if (availabilityResult.isFailure()) {
                String error = availabilityResult.getError().orElse("Unknown error");
                logger.error("Calendar availability check failed: {}", error);
                return ActionResult.failure("I'm having trouble checking the calendar: " + error);
            }

            AvailabilityResult availability = availabilityResult.getValue().orElseThrow();

            // Check if the requested slot is available
            boolean slotAvailable = availability.isAvailable(requestedSlot);

            // Create metadata
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("requestedTime", requestedDateTime.toString());
            metadata.put("durationMinutes", durationMinutes);
            metadata.put("isAvailable", slotAvailable);
            metadata.put("busySlotsCount", availability.busySlots().size());
            metadata.put("freeSlotsCount", availability.freeSlots().size());

            if (slotAvailable) {
                logger.info("Time slot is available: {}", requestedDateTime);
            } else {
                logger.info("Time slot is not available: {}", requestedDateTime);
                metadata.put("reason", "Time slot conflicts with existing appointments");
            }

            return ActionResult.success(availability, metadata);

        } catch (Exception e) {
            logger.error("Failed to check availability: {}", e.getMessage(), e);
            return ActionResult.failure("I couldn't check availability at this time: " + e.getMessage());
        }
    }

    @Override
    public boolean canExecute(ActionContext context) {
        // Can execute if datetime is present in slots
        return context.slots().getDateTimeISO().isPresent();
    }

    @Override
    public String getDescription() {
        return "Checks calendar availability for a requested time slot";
    }

    /**
     * Extracts duration from slots by looking up the service definition.
     * Falls back to default duration if service type is not specified or not found.
     *
     * @param slots the conversation slots
     * @param tenantId the tenant ID
     * @return duration in minutes
     */
    private int extractDuration(ConversationSlot slots, java.util.UUID tenantId) {
        // Try to get service type from slots
        var serviceTypeName = slots.getServiceType();
        if (serviceTypeName.isEmpty()) {
            logger.debug("No service type in slots, using default duration: {} minutes", DEFAULT_DURATION_MINUTES);
            return DEFAULT_DURATION_MINUTES;
        }

        // Look up service definition by name
        var serviceOpt = serviceRepository.findByTenantIdAndName(tenantId, serviceTypeName.get());

        if (serviceOpt.isEmpty()) {
            logger.debug("Service type '{}' not found for tenant {}, using default duration: {} minutes",
                    serviceTypeName.get(), tenantId, DEFAULT_DURATION_MINUTES);
            return DEFAULT_DURATION_MINUTES;
        }

        ServiceDefinition service = serviceOpt.get();
        int duration = service.getDurationMinutes();

        logger.debug("Using service '{}' duration: {} minutes", service.getName(), duration);
        return duration;
    }
}
