package com.worksphere.secretary.booking.application;

import com.worksphere.secretary.booking.application.command.*;
import com.worksphere.secretary.booking.application.query.AppointmentQueryService;
import com.worksphere.secretary.booking.domain.model.Appointment;
import com.worksphere.secretary.booking.domain.model.AppointmentStatus;
import com.worksphere.secretary.booking.domain.model.ServiceType;
import com.worksphere.secretary.booking.domain.model.TimeSlot;
import com.worksphere.secretary.booking.domain.service.BookingService;
import com.worksphere.secretary.domain.core.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * High-level Application Service for the Booking module.
 * This is the main entry point for booking operations, providing a facade over:
 * - Command handlers (write operations)
 * - Query services (read operations)
 * - Domain services (business logic)
 * <p>
 * This follows the CQRS pattern and provides a clean API for other modules.
 */
@Service
public class BookingApplicationService {

    private static final Logger logger = LoggerFactory.getLogger(BookingApplicationService.class);

    private final BookingCommandHandler commandHandler;
    private final AppointmentQueryService queryService;
    private final BookingService bookingService;

    public BookingApplicationService(
            BookingCommandHandler commandHandler,
            AppointmentQueryService queryService,
            BookingService bookingService) {
        this.commandHandler = commandHandler;
        this.queryService = queryService;
        this.bookingService = bookingService;
    }

    // ===========================
    // COMMAND OPERATIONS (Write)
    // ===========================

    /**
     * Creates a new booking.
     *
     * @param command The create booking command
     * @return Result containing the created appointment or error
     */
    public Result<Appointment> createBooking(CreateBookingCommand command) {
        logger.info("Creating booking for tenant: {}", command.tenantId());
        return commandHandler.handle(command);
    }

    /**
     * Reschedules an existing booking.
     *
     * @param command The reschedule booking command
     * @return Result containing the rescheduled appointment or error
     */
    public Result<Appointment> rescheduleBooking(RescheduleBookingCommand command) {
        logger.info("Rescheduling booking: {}", command.appointmentId());
        return commandHandler.handle(command);
    }

    /**
     * Cancels an existing booking.
     *
     * @param command The cancel booking command
     * @return Result containing the cancelled appointment or error
     */
    public Result<Appointment> cancelBooking(CancelBookingCommand command) {
        logger.info("Cancelling booking: {}", command.appointmentId());
        return commandHandler.handle(command);
    }

    /**
     * Confirms an existing booking.
     *
     * @param command The confirm booking command
     * @return Result containing the confirmed appointment or error
     */
    public Result<Appointment> confirmBooking(ConfirmBookingCommand command) {
        logger.info("Confirming booking: {}", command.appointmentId());
        return commandHandler.handle(command);
    }

    // ===========================
    // QUERY OPERATIONS (Read)
    // ===========================

    /**
     * Finds an appointment by ID, scoped to a tenant.
     *
     * @param tenantId      The tenant ID
     * @param appointmentId The appointment ID
     * @return Optional containing the appointment if found and owned by the tenant
     */
    public Optional<Appointment> findAppointmentById(UUID tenantId, UUID appointmentId) {
        return queryService.findById(tenantId, appointmentId);
    }

    /**
     * Finds all appointments for a tenant with pagination.
     *
     * @param tenantId The tenant ID
     * @param pageable Pagination information
     * @return Page of appointments
     */
    public Page<Appointment> findAppointmentsByTenant(UUID tenantId, Pageable pageable) {
        return queryService.findByTenantId(tenantId, pageable);
    }

    /**
     * Finds appointments for a tenant with a specific status.
     *
     * @param tenantId The tenant ID
     * @param status   The appointment status
     * @param pageable Pagination information
     * @return Page of appointments
     */
    public Page<Appointment> findAppointmentsByTenantAndStatus(
            UUID tenantId,
            AppointmentStatus status,
            Pageable pageable) {
        return queryService.findByTenantIdAndStatus(tenantId, status, pageable);
    }

    /**
     * Finds appointments for a customer, scoped to a tenant.
     *
     * @param tenantId   The tenant ID
     * @param customerId The customer ID
     * @param pageable   Pagination information
     * @return Page of appointments
     */
    public Page<Appointment> findAppointmentsByCustomer(UUID tenantId, UUID customerId, Pageable pageable) {
        return queryService.findByCustomerId(tenantId, customerId, pageable);
    }

    /**
     * Finds upcoming appointments for a tenant.
     *
     * @param tenantId The tenant ID
     * @param from     Start of time range
     * @param pageable Pagination information
     * @return Page of upcoming appointments
     */
    public Page<Appointment> findUpcomingAppointments(
            UUID tenantId,
            LocalDateTime from,
            Pageable pageable) {
        return queryService.findUpcomingAppointments(tenantId, from, pageable);
    }

    /**
     * Finds appointments within a date range.
     *
     * @param tenantId The tenant ID
     * @param from     Start of time range
     * @param to       End of time range
     * @param pageable Pagination information
     * @return Page of appointments
     */
    public Page<Appointment> findAppointmentsByDateRange(
            UUID tenantId,
            LocalDateTime from,
            LocalDateTime to,
            Pageable pageable) {
        return queryService.findByDateRange(tenantId, from, to, pageable);
    }

    /**
     * Finds active appointments for a tenant.
     *
     * @param tenantId The tenant ID
     * @param pageable Pagination information
     * @return Page of active appointments
     */
    public Page<Appointment> findActiveAppointments(UUID tenantId, Pageable pageable) {
        return queryService.findActiveAppointments(tenantId, pageable);
    }

    /**
     * Counts total appointments for a tenant.
     *
     * @param tenantId The tenant ID
     * @return Total count
     */
    public long countAppointmentsByTenant(UUID tenantId) {
        return queryService.countByTenantId(tenantId);
    }

    /**
     * Counts appointments with a specific status.
     *
     * @param tenantId The tenant ID
     * @param status   The appointment status
     * @return Count of appointments
     */
    public long countAppointmentsByTenantAndStatus(UUID tenantId, AppointmentStatus status) {
        return queryService.countByTenantIdAndStatus(tenantId, status);
    }

    /**
     * Finds appointments by source call ID, scoped to a tenant.
     *
     * @param tenantId     The tenant ID
     * @param sourceCallId The source call ID
     * @return List of appointments owned by the tenant
     */
    public List<Appointment> findAppointmentsBySourceCall(UUID tenantId, String sourceCallId) {
        return queryService.findBySourceCallId(tenantId, sourceCallId);
    }

    /**
     * Finds appointment by calendar event ID, scoped to a tenant.
     *
     * @param tenantId        The tenant ID
     * @param calendarEventId The calendar event ID
     * @return Optional containing the appointment if found and owned by the tenant
     */
    public Optional<Appointment> findAppointmentByCalendarEventId(UUID tenantId, String calendarEventId) {
        return queryService.findByCalendarEventId(tenantId, calendarEventId);
    }

    // ===========================
    // AVAILABILITY OPERATIONS
    // ===========================

    /**
     * Gets available time slots for booking.
     *
     * @param tenantId    The tenant ID
     * @param date        The date to check
     * @param serviceType The service type
     * @return List of available time slots
     */
    public List<TimeSlot> findAvailableSlots(
            UUID tenantId,
            LocalDate date,
            ServiceType serviceType) {
        logger.debug("Finding available slots for tenant: {} on date: {}", tenantId, date);
        return bookingService.findAvailableSlots(tenantId, date, serviceType);
    }

    /**
     * Checks if an appointment can be rescheduled, scoped to a tenant.
     *
     * @param tenantId      The tenant ID
     * @param appointmentId The appointment ID
     * @return true if rescheduling is allowed
     */
    public boolean canRescheduleAppointment(UUID tenantId, UUID appointmentId) {
        Optional<Appointment> appointmentOpt = queryService.findById(tenantId, appointmentId);
        return appointmentOpt
                .filter(bookingService::canReschedule)
                .isPresent();
    }
}
