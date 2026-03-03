package com.worksphere.secretary.conversation.domain.action.impl;

import com.worksphere.secretary.booking.application.BookingApplicationService;
import com.worksphere.secretary.booking.application.command.CreateBookingCommand;
import com.worksphere.secretary.booking.domain.model.Appointment;
import com.worksphere.secretary.booking.domain.model.Customer;
import com.worksphere.secretary.booking.domain.model.ServiceType;
import com.worksphere.secretary.booking.domain.model.TimeSlot;
import com.worksphere.secretary.booking.infrastructure.security.BlindIndexService;
import com.worksphere.secretary.booking.repository.CustomerRepository;
import com.worksphere.secretary.conversation.domain.action.Action;
import com.worksphere.secretary.tenant.domain.ServiceDefinition;
import com.worksphere.secretary.tenant.infrastructure.persistence.ServiceRepository;
import com.worksphere.secretary.conversation.domain.action.ActionContext;
import com.worksphere.secretary.conversation.domain.action.ActionResult;
import com.worksphere.secretary.conversation.domain.model.ConversationSlot;
import com.worksphere.secretary.conversation.infrastructure.logging.LogMasker;
import com.worksphere.secretary.domain.core.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.worksphere.secretary.booking.domain.model.AppointmentStatus;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.UUID;
import org.springframework.dao.DataAccessException;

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

    private final BookingApplicationService bookingService;
    private final CustomerRepository customerRepository;
    private final ServiceRepository serviceRepository;
    private final BlindIndexService blindIndexService;

    public CreateBookingAction(
            BookingApplicationService bookingService,
            CustomerRepository customerRepository,
            ServiceRepository serviceRepository,
            BlindIndexService blindIndexService
    ) {
        this.bookingService = Objects.requireNonNull(
            bookingService,
            "BookingApplicationService cannot be null"
        );
        this.customerRepository = Objects.requireNonNull(
            customerRepository,
            "CustomerRepository cannot be null"
        );
        this.serviceRepository = Objects.requireNonNull(
            serviceRepository,
            "ServiceRepository cannot be null"
        );
        this.blindIndexService = Objects.requireNonNull(
            blindIndexService,
            "BlindIndexService cannot be null"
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

            // Idempotency guard: return existing booking if one already exists for this conversation
            String sourceCallId = context.conversation().getId().toString();
            List<Appointment> existing = bookingService.findAppointmentsBySourceCall(
                context.tenantId().value(), sourceCallId);
            if (existing.stream().anyMatch(a ->
                    a.getStatus() == AppointmentStatus.SCHEDULED ||
                    a.getStatus() == AppointmentStatus.CONFIRMED  ||
                    a.getStatus() == AppointmentStatus.RESCHEDULED)) {
                Appointment existingAppt = existing.stream()
                    .filter(a -> a.getStatus() == AppointmentStatus.SCHEDULED ||
                                 a.getStatus() == AppointmentStatus.CONFIRMED  ||
                                 a.getStatus() == AppointmentStatus.RESCHEDULED)
                    .findFirst().orElseThrow();
                logger.info("Idempotency: booking already exists for conversation {}, returning existing: {}",
                    sourceCallId, existingAppt.getId());
                Map<String, Object> metadata = new HashMap<>();
                metadata.put("appointmentId", existingAppt.getId());
                metadata.put("customerName", customerName);
                metadata.put("serviceType", serviceTypeName);
                metadata.put("scheduledAt", dateTime.toString());
                metadata.put("status", existingAppt.getStatus().name());
                return ActionResult.success(existingAppt, metadata);
            }

            // Caller's verified session phone (used to detect self-service vs third-party bookings)
            String callerPhone = context.conversation().getCallerId().identifier();

            // Get service duration from repository — fail fast if service not configured
            OptionalInt durationOpt = getServiceDuration(context.tenantId().value(), serviceTypeName);
            if (durationOpt.isEmpty()) {
                return ActionResult.failure(
                    "Service type '" + serviceTypeName + "' is not configured for this tenant. Cannot create booking."
                );
            }
            int durationMinutes = durationOpt.getAsInt();

            // Create service type with actual duration
            ServiceType serviceType = ServiceType.of(serviceTypeName, durationMinutes);

            // Create time slot with actual duration
            Duration duration = Duration.ofMinutes(durationMinutes);
            TimeSlot timeSlot = TimeSlot.of(dateTime, duration);

            // Compute blind indexes for searchable PII fields
            String phoneIndex = blindIndexService.compute(customerPhone);
            String emailIndex = blindIndexService.compute(customerEmail);

            // Find or create customer
            UUID customerId = findOrCreateCustomer(
                context.tenantId().value(),
                customerName,
                customerPhone,
                phoneIndex,
                customerEmail,
                emailIndex,
                callerPhone
            );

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

            logger.debug("Creating booking for [CUSTOMER] at {} for service {}", dateTime, serviceTypeName);

            // Execute the command
            Result<Appointment> result = bookingService.createBooking(command);

            if (result.isFailure()) {
                String error = result.getError().orElse("Unknown error");
                logger.error("Failed to create booking: {}", error);
                return ActionResult.failure("I couldn't create the booking: " + error);
            }

            Appointment appointment = result.getValue().orElseThrow();

            logger.info("Successfully created booking: {} for customer: [CUSTOMER] at {}",
                appointment.getId(), dateTime);

            // Create metadata
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("appointmentId", appointment.getId());
            metadata.put("customerName", customerName);
            metadata.put("serviceType", serviceTypeName);
            metadata.put("scheduledAt", dateTime.toString());
            metadata.put("status", appointment.getStatus().name());

            return ActionResult.success(appointment, metadata);

        } catch (IllegalStateException e) {
            // Thrown by BlindIndexService.compute() on encryption failure
            logger.error("Failed to create booking due to infrastructure failure: {}", e.getMessage(), e);
            return ActionResult.failure("I'm unable to complete your booking right now. Please try again or ask to speak with a representative.");
        } catch (DataAccessException e) {
            logger.error("Failed to create booking due to database error: {}", e.getMessage(), e);
            return ActionResult.failure("I'm unable to complete your booking right now. Please try again or ask to speak with a representative.");
        } catch (RuntimeException e) {
            logger.error("Unexpected error creating booking: {}", e.getMessage(), e);
            return ActionResult.failure("I'm unable to complete your booking right now. Please try again or ask to speak with a representative.");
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

    /**
     * Finds an existing customer or creates a new one.
     * <p>
     * Lookup strategy:
     * 1. Try to find by phone number (primary identifier)
     * 2. If not found by phone, try by email (if email provided)
     * 3. If not found, create a new customer
     * 4. Update last_contact_at timestamp
     * <p>
     * Contact info update policy (PII protection):
     * - Self-service (callerPhone == bookingPhone): full update via updateContactInfo
     * - Third-party booking or email-path match: enrich-only via enrichContactInfo
     *   (only fills blank fields; never overwrites existing data)
     *
     * @param tenantId      Tenant ID
     * @param name          Customer name
     * @param phoneNumber   Customer phone number
     * @param email         Customer email (optional)
     * @param callerPhone   Caller's verified session phone number
     * @return Customer ID
     */
    private UUID findOrCreateCustomer(
            UUID tenantId,
            String name,
            String phoneNumber,
            String phoneIndex,
            String email,
            String emailIndex,
            String callerPhone
    ) {
        logger.debug("Finding or creating customer: phone={}, email={}", LogMasker.maskPhoneNumber(phoneNumber), LogMasker.maskEmail(email));

        boolean isSelfService = phoneNumber.equals(callerPhone);

        // 1. Try to find by phone number index (tenant-scoped)
        var customerByPhone = customerRepository.findByTenantIdAndPhoneNumberIndex(tenantId, phoneIndex);
        if (customerByPhone.isPresent()) {
            Customer customer = customerByPhone.get();
            logger.debug("Found existing customer by phone: {}", customer.getId());

            if (isSelfService) {
                // Caller owns this number → full update allowed
                customer.updateContactInfo(name, email, emailIndex);
            } else {
                // Third-party booking → enrich only (never overwrite existing data)
                customer.enrichContactInfo(name, email, emailIndex);
            }
            customer.recordContact();
            customerRepository.save(customer);

            return customer.getId();
        }

        // 2. Try to find by email index if provided (tenant-scoped)
        if (email != null && !email.isBlank()) {
            var customerByEmail = customerRepository.findByTenantIdAndEmailIndex(tenantId, emailIndex);
            if (customerByEmail.isPresent()) {
                Customer customer = customerByEmail.get();
                logger.debug("Found existing customer by email: {}", customer.getId());

                // Phone didn't match → enrich only (identity not confirmed)
                customer.enrichContactInfo(name, null, null);
                customer.recordContact();
                customerRepository.save(customer);

                return customer.getId();
            }
        }

        // 3. Create new customer
        Customer newCustomer = Customer.create(tenantId, name, phoneNumber, phoneIndex, email, emailIndex);
        Customer savedCustomer = customerRepository.save(newCustomer);

        logger.info("Created new customer: {} for tenant: {}", savedCustomer.getId(), tenantId);

        return savedCustomer.getId();
    }

    private OptionalInt getServiceDuration(UUID tenantId, String serviceTypeName) {
        var serviceOpt = serviceRepository.findByTenantIdAndName(tenantId, serviceTypeName);

        if (serviceOpt.isEmpty()) {
            logger.warn("Service type '{}' not found for tenant {} — cannot determine booking duration",
                    serviceTypeName, tenantId);
            return OptionalInt.empty();
        }

        ServiceDefinition service = serviceOpt.get();
        int duration = service.getDurationMinutes();

        logger.debug("Using service '{}' duration: {} minutes for booking", service.getName(), duration);
        return OptionalInt.of(duration);
    }
}
