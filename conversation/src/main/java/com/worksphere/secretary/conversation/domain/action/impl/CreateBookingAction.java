package com.worksphere.secretary.conversation.domain.action.impl;

import com.worksphere.secretary.booking.application.BookingApplicationService;
import com.worksphere.secretary.booking.application.command.CreateBookingCommand;
import com.worksphere.secretary.booking.domain.model.Appointment;
import com.worksphere.secretary.booking.domain.model.ServiceType;
import com.worksphere.secretary.booking.domain.model.TimeSlot;
import com.worksphere.secretary.conversation.domain.action.Action;
import com.worksphere.secretary.conversation.domain.action.ActionContext;
import com.worksphere.secretary.conversation.domain.action.ActionResult;
import com.worksphere.secretary.conversation.domain.model.ConversationSlot;
import com.worksphere.secretary.domain.core.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Action for creating a new booking/appointment.
 * <p>
 * This action creates a booking in the system and (if configured) in the
 * calendar. It requires all booking slots to be filled:
 * - customer_name
 * - customer_phone
 * - service_type
 * - datetime_iso
 * <p>
 * Optional slots:
 * - customer_email
 * <p>
 * The action delegates to BookingApplicationService which handles:
 * - Creating the appointment in the database
 * - Syncing with calendar
 * - Publishing domain events
 * - Triggering webhooks
 */
public class CreateBookingAction implements Action<Appointment> {

    private static final Logger logger = LoggerFactory.getLogger(CreateBookingAction.class);
    private static final String ACTION_NAME = "CREATE_BOOKING";

    // Default service duration if not specified
    private static final int DEFAULT_DURATION_MINUTES = 60;

    private final BookingApplicationService bookingService;

    public CreateBookingAction(BookingApplicationService bookingService) {
        this.bookingService = Objects.requireNonNull(
            bookingService,
            "BookingApplicationService cannot be null"
        );
    }

    @Override
    public String getName() {
        return ACTION_NAME;
    }

    @Override
    public ActionResult<Appointment> execute(ActionContext context) {
        logger.info("Executing create booking for tenant: {}", context.tenantId());

        try {
            // Extract required information from slots
            ConversationSlot slots = context.slots();

            String customerName = slots.getCustomerName().orElse(null);
            String customerPhone = slots.getCustomerPhone().orElse(null);
            String serviceTypeName = slots.getServiceType().orElse(null);
            LocalDateTime dateTime = slots.getDateTimeISO().orElse(null);

            // Validate required fields
            if (customerName == null || customerName.isBlank()) {
                return ActionResult.failure("Customer name is required to create a booking");
            }
            if (customerPhone == null || customerPhone.isBlank()) {
                return ActionResult.failure("Customer phone number is required to create a booking");
            }
            if (serviceTypeName == null || serviceTypeName.isBlank()) {
                return ActionResult.failure("Service type is required to create a booking");
            }
            if (dateTime == null) {
                return ActionResult.failure("Date and time are required to create a booking");
            }

            // Optional fields
            String customerEmail = slots.getCustomerEmail().orElse(null);

            // Create service type (for MVP, use the name and default duration; later this should lookup from configuration)
            ServiceType serviceType = ServiceType.of(serviceTypeName, DEFAULT_DURATION_MINUTES);

            // Create time slot
            Duration duration = Duration.ofMinutes(DEFAULT_DURATION_MINUTES);
            TimeSlot timeSlot = TimeSlot.of(dateTime, duration);

            // Generate customer ID (for MVP, use UUID; later this should handle existing customers)
            UUID customerId = UUID.randomUUID();

            // Get source call ID from conversation
            String sourceCallId = context.conversation().getId().toString();

            // Build the command
            CreateBookingCommand command = new CreateBookingCommand(
                context.tenantId().value(),
                customerId,
                serviceType,
                timeSlot,
                customerName,
                customerPhone,
                customerEmail,
                sourceCallId
            );

            logger.debug("Creating booking for {} at {} for service {}",
                customerName, dateTime, serviceTypeName);

            // Execute the command
            Result<Appointment> result = bookingService.createBooking(command);

            if (result.isFailure()) {
                String error = result.getError().orElse("Unknown error");
                logger.error("Failed to create booking: {}", error);
                return ActionResult.failure("I couldn't create the booking: " + error);
            }

            Appointment appointment = result.getValue().orElseThrow();

            logger.info("Successfully created booking: {} for customer: {} at {}",
                appointment.getId(), customerName, dateTime);

            // Create metadata
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("appointmentId", appointment.getId());
            metadata.put("customerName", customerName);
            metadata.put("serviceType", serviceTypeName);
            metadata.put("scheduledAt", dateTime.toString());
            metadata.put("status", appointment.getStatus().name());

            return ActionResult.success(appointment, metadata);

        } catch (Exception e) {
            logger.error("Failed to create booking: {}", e.getMessage(), e);
            return ActionResult.failure("I encountered an error while creating your booking: " + e.getMessage());
        }
    }

    @Override
    public boolean canExecute(ActionContext context) {
        // Can execute if all required booking slots are present
        return context.slots().hasRequiredBookingSlots();
    }

    @Override
    public String getDescription() {
        return "Creates a new booking/appointment in the system";
    }
}
