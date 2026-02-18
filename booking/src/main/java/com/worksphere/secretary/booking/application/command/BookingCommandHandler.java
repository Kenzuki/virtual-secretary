package com.worksphere.secretary.booking.application.command;

import com.worksphere.secretary.booking.application.AppointmentApplicationService;
import com.worksphere.secretary.booking.domain.model.Appointment;
import com.worksphere.secretary.booking.domain.service.BookingService;
import com.worksphere.secretary.booking.repository.AppointmentRepository;
import com.worksphere.secretary.domain.core.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Command handler for booking-related commands.
 * Orchestrates domain services and application services to execute commands.
 * <p>
 * This follows the CQRS pattern - commands change state, queries read state.
 */
@Component
public class BookingCommandHandler {

    private static final Logger logger = LoggerFactory.getLogger(BookingCommandHandler.class);

    private final BookingService bookingService;
    private final AppointmentApplicationService appointmentApplicationService;
    private final AppointmentRepository appointmentRepository;

    public BookingCommandHandler(
            BookingService bookingService,
            AppointmentApplicationService appointmentApplicationService,
            AppointmentRepository appointmentRepository) {
        this.bookingService = bookingService;
        this.appointmentApplicationService = appointmentApplicationService;
        this.appointmentRepository = appointmentRepository;
    }

    /**
     * Handles the CreateBookingCommand.
     * Creates a new appointment with availability validation and persists it.
     *
     * @param command The create booking command
     * @return Result containing the created appointment or error
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Result<Appointment> handle(CreateBookingCommand command) {
        logger.info("Handling CreateBookingCommand for tenant: {}, customer: {}",
                command.tenantId(), command.customerId());

        // 1. Use domain service to create appointment (with business rule validation)
        Result<Appointment> appointmentResult = bookingService.createAppointment(
                command.tenantId(),
                command.customerId(),
                command.serviceType(),
                command.timeSlot(),
                command.customerName(),
                command.customerPhone(),
                command.customerEmail(),
                command.sourceCallId()
        );

        if (appointmentResult.isFailure()) {
            logger.warn("Failed to create appointment: {}", appointmentResult.getError().orElse("Unknown error"));
            return appointmentResult;
        }

        Appointment appointment = appointmentResult.getValue().orElseThrow();

        // 2. Add notes if provided
        if (command.notes() != null && !command.notes().isBlank()) {
            appointment.updateNotes(command.notes());
        }

        // 3. Persist appointment and publish events
        Appointment savedAppointment = appointmentApplicationService.save(appointment);

        logger.info("Successfully created appointment: {} for tenant: {}",
                savedAppointment.getId(), savedAppointment.getTenantId());

        return Result.success(savedAppointment);
    }

    /**
     * Handles the RescheduleBookingCommand.
     * Reschedules an existing appointment with policy validation.
     *
     * @param command The reschedule booking command
     * @return Result containing the rescheduled appointment or error
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Result<Appointment> handle(RescheduleBookingCommand command) {
        logger.info("Handling RescheduleBookingCommand for appointment: {} tenant: {}",
                command.appointmentId(), command.tenantId());

        // 1. Load existing appointment (tenant-scoped to enforce ownership)
        Appointment appointment = appointmentRepository.findByIdAndTenantId(
                command.appointmentId(), command.tenantId())
                .orElse(null);

        if (appointment == null) {
            logger.warn("Appointment not found: {}", command.appointmentId());
            return Result.failure("Appointment not found");
        }

        // 2. Use domain service to reschedule (with policy validation)
        Result<Appointment> rescheduleResult = bookingService.rescheduleAppointment(
                appointment,
                command.newTimeSlot()
        );

        if (rescheduleResult.isFailure()) {
            logger.warn("Failed to reschedule appointment {}: {}",
                    command.appointmentId(),
                    rescheduleResult.getError().orElse("Unknown error"));
            return rescheduleResult;
        }

        // 3. Persist changes and publish events
        Appointment savedAppointment = appointmentApplicationService.save(appointment);

        logger.info("Successfully rescheduled appointment: {} to {}",
                savedAppointment.getId(),
                savedAppointment.getTimeSlot().start());

        return Result.success(savedAppointment);
    }

    /**
     * Handles the CancelBookingCommand.
     * Cancels an existing appointment.
     *
     * @param command The cancel booking command
     * @return Result containing the cancelled appointment or error
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Result<Appointment> handle(CancelBookingCommand command) {
        logger.info("Handling CancelBookingCommand for appointment: {} tenant: {}",
                command.appointmentId(), command.tenantId());

        // 1. Load existing appointment (tenant-scoped to enforce ownership)
        Appointment appointment = appointmentRepository.findByIdAndTenantId(
                command.appointmentId(), command.tenantId())
                .orElse(null);

        if (appointment == null) {
            logger.warn("Appointment not found: {}", command.appointmentId());
            return Result.failure("Appointment not found");
        }

        // 2. Cancel the appointment (domain logic)
        Result<Appointment> cancelResult = appointment.cancel(command.reason());

        if (cancelResult.isFailure()) {
            logger.warn("Failed to cancel appointment {}: {}",
                    command.appointmentId(),
                    cancelResult.getError().orElse("Unknown error"));
            return cancelResult;
        }

        // 3. Persist changes and publish events
        Appointment savedAppointment = appointmentApplicationService.save(appointment);

        logger.info("Successfully cancelled appointment: {}", savedAppointment.getId());

        return Result.success(savedAppointment);
    }

    /**
     * Handles the ConfirmBookingCommand.
     * Confirms an existing appointment.
     *
     * @param command The confirm booking command
     * @return Result containing the confirmed appointment or error
     */
    @Transactional
    public Result<Appointment> handle(ConfirmBookingCommand command) {
        logger.info("Handling ConfirmBookingCommand for appointment: {} tenant: {}",
                command.appointmentId(), command.tenantId());

        // 1. Load existing appointment (tenant-scoped to enforce ownership)
        Appointment appointment = appointmentRepository.findByIdAndTenantId(
                command.appointmentId(), command.tenantId())
                .orElse(null);

        if (appointment == null) {
            logger.warn("Appointment not found: {}", command.appointmentId());
            return Result.failure("Appointment not found");
        }

        // 2. Confirm the appointment (domain logic)
        Result<Appointment> confirmResult = appointment.confirm();

        if (confirmResult.isFailure()) {
            logger.warn("Failed to confirm appointment {}: {}",
                    command.appointmentId(),
                    confirmResult.getError().orElse("Unknown error"));
            return confirmResult;
        }

        // 3. Persist changes and publish events
        Appointment savedAppointment = appointmentApplicationService.save(appointment);

        logger.info("Successfully confirmed appointment: {}", savedAppointment.getId());

        return Result.success(savedAppointment);
    }
}
