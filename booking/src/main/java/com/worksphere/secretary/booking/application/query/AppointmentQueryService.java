package com.worksphere.secretary.booking.application.query;

import com.worksphere.secretary.booking.domain.model.Appointment;
import com.worksphere.secretary.booking.domain.model.AppointmentStatus;
import com.worksphere.secretary.booking.repository.AppointmentRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Query service for reading appointment data.
 * This is the read-side of CQRS pattern - optimized for queries, not commands.
 */
@Service
@Transactional(readOnly = true)
public class AppointmentQueryService {

    private final AppointmentRepository appointmentRepository;

    public AppointmentQueryService(AppointmentRepository appointmentRepository) {
        this.appointmentRepository = appointmentRepository;
    }

    /**
     * Finds an appointment by its ID, scoped to a tenant.
     *
     * @param tenantId      The tenant ID
     * @param appointmentId The appointment ID
     * @return Optional containing the appointment if found and owned by the tenant
     */
    public Optional<Appointment> findById(UUID tenantId, UUID appointmentId) {
        return appointmentRepository.findByIdAndTenantId(appointmentId, tenantId);
    }

    /**
     * Finds all appointments for a tenant.
     *
     * @param tenantId The tenant ID
     * @param pageable Pagination information
     * @return Page of appointments
     */
    public Page<Appointment> findByTenantId(UUID tenantId, Pageable pageable) {
        return appointmentRepository.findByTenantId(tenantId, pageable);
    }

    /**
     * Finds appointments for a tenant with a specific status.
     *
     * @param tenantId The tenant ID
     * @param status   The appointment status
     * @param pageable Pagination information
     * @return Page of appointments
     */
    public Page<Appointment> findByTenantIdAndStatus(
            UUID tenantId,
            AppointmentStatus status,
            Pageable pageable) {
        return appointmentRepository.findByTenantIdAndStatus(tenantId, status, pageable);
    }

    /**
     * Finds appointments for a customer, scoped to a tenant.
     *
     * @param tenantId   The tenant ID
     * @param customerId The customer ID
     * @param pageable   Pagination information
     * @return Page of appointments
     */
    public Page<Appointment> findByCustomerId(UUID tenantId, UUID customerId, Pageable pageable) {
        return appointmentRepository.findByTenantIdAndCustomerId(tenantId, customerId, pageable);
    }

    /**
     * Finds upcoming appointments for a tenant.
     * Upcoming means scheduled for future dates and not cancelled/completed.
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
        return appointmentRepository.findByTenantIdAndTimeSlotStartAfter(tenantId, from, pageable);
    }

    /**
     * Finds appointments within a date range for a tenant.
     *
     * @param tenantId The tenant ID
     * @param from     Start of time range
     * @param to       End of time range
     * @param pageable Pagination information
     * @return Page of appointments in the range
     */
    public Page<Appointment> findByDateRange(
            UUID tenantId,
            LocalDateTime from,
            LocalDateTime to,
            Pageable pageable) {
        return appointmentRepository.findByTenantIdAndTimeSlotStartBetween(
                tenantId, from, to, pageable);
    }

    /**
     * Finds active (not cancelled/completed) appointments for a tenant.
     *
     * @param tenantId The tenant ID
     * @param pageable Pagination information
     * @return Page of active appointments
     */
    public Page<Appointment> findActiveAppointments(UUID tenantId, Pageable pageable) {
        List<AppointmentStatus> activeStatuses = List.of(
                AppointmentStatus.SCHEDULED,
                AppointmentStatus.CONFIRMED,
                AppointmentStatus.RESCHEDULED
        );
        return appointmentRepository.findByTenantIdAndStatusIn(tenantId, activeStatuses, pageable);
    }

    /**
     * Counts total appointments for a tenant.
     *
     * @param tenantId The tenant ID
     * @return Total count of appointments
     */
    public long countByTenantId(UUID tenantId) {
        return appointmentRepository.countByTenantId(tenantId);
    }

    /**
     * Counts appointments with a specific status for a tenant.
     *
     * @param tenantId The tenant ID
     * @param status   The appointment status
     * @return Count of appointments with the status
     */
    public long countByTenantIdAndStatus(UUID tenantId, AppointmentStatus status) {
        return appointmentRepository.countByTenantIdAndStatus(tenantId, status);
    }

    /**
     * Finds appointments by source call ID, scoped to a tenant.
     * Useful for tracking which appointments were created from which call.
     *
     * @param tenantId     The tenant ID
     * @param sourceCallId The source call ID
     * @return List of appointments created from that call owned by the tenant
     */
    public List<Appointment> findBySourceCallId(UUID tenantId, String sourceCallId) {
        return appointmentRepository.findByTenantIdAndSourceCallId(tenantId, sourceCallId);
    }

    /**
     * Finds appointments by calendar event ID, scoped to a tenant.
     * Useful for syncing with external calendar systems.
     *
     * @param tenantId        The tenant ID
     * @param calendarEventId The calendar event ID
     * @return Optional containing the appointment if found and owned by the tenant
     */
    public Optional<Appointment> findByCalendarEventId(UUID tenantId, String calendarEventId) {
        return appointmentRepository.findByTenantIdAndCalendarEventId(tenantId, calendarEventId);
    }
}
