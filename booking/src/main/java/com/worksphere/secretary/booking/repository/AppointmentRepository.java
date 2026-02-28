package com.worksphere.secretary.booking.repository;

import com.worksphere.secretary.booking.domain.model.Appointment;
import com.worksphere.secretary.booking.domain.model.AppointmentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for Appointment aggregate root.
 * Provides data access methods with multi-tenancy support.
 */
@Repository
public interface AppointmentRepository extends JpaRepository<Appointment, UUID> {

    /**
     * Find appointment by ID and tenant ID for tenant isolation.
     */
    Optional<Appointment> findByIdAndTenantId(UUID id, UUID tenantId);

    /**
     * Find all appointments for a specific tenant.
     */
    List<Appointment> findByTenantId(UUID tenantId);

    /**
     * Find all appointments for a specific tenant with pagination.
     */
    Page<Appointment> findByTenantId(UUID tenantId, Pageable pageable);

    /**
     * Find appointments by tenant and status.
     */
    List<Appointment> findByTenantIdAndStatus(UUID tenantId, AppointmentStatus status);

    /**
     * Find appointments by tenant and status with pagination.
     */
    Page<Appointment> findByTenantIdAndStatus(UUID tenantId, AppointmentStatus status, Pageable pageable);

    /**
     * Find appointments by tenant ID and customer ID with pagination.
     * Always scoped by tenant to prevent cross-tenant data leakage.
     */
    Page<Appointment> findByTenantIdAndCustomerId(UUID tenantId, UUID customerId, Pageable pageable);

    /**
     * Find appointments by tenant and multiple statuses with pagination.
     */
    Page<Appointment> findByTenantIdAndStatusIn(UUID tenantId, List<AppointmentStatus> statuses, Pageable pageable);

    /**
     * Find appointments by tenant after a specific time with pagination.
     */
    Page<Appointment> findByTenantIdAndTimeSlotStartAfter(UUID tenantId, LocalDateTime after, Pageable pageable);

    /**
     * Find appointments by tenant within a time range with pagination.
     */
    @Query("""
        SELECT a FROM Appointment a
        WHERE a.tenantId = :tenantId
        AND a.timeSlot.start >= :from
        AND a.timeSlot.start < :to
        ORDER BY a.timeSlot.start ASC
        """)
    Page<Appointment> findByTenantIdAndTimeSlotStartBetween(
            @Param("tenantId") UUID tenantId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            Pageable pageable
    );

    /**
     * Count total appointments for a tenant.
     */
    long countByTenantId(UUID tenantId);

    /**
     * Find appointments by source call ID.
     */
    List<Appointment> findBySourceCallId(String sourceCallId);

    /**
     * Find appointments by source call ID for a specific tenant.
     */
    List<Appointment> findByTenantIdAndSourceCallId(UUID tenantId, String sourceCallId);

    /**
     * Find appointment by calendar event ID.
     */
    Optional<Appointment> findByCalendarEventId(String calendarEventId);

    /**
     * Find active appointments (scheduled, confirmed, rescheduled) for a tenant.
     */
    @Query("""
        SELECT a FROM Appointment a
        WHERE a.tenantId = :tenantId
        AND a.status IN ('SCHEDULED', 'CONFIRMED', 'RESCHEDULED')
        ORDER BY a.timeSlot.start ASC
        """)
    List<Appointment> findActiveAppointmentsByTenantId(@Param("tenantId") UUID tenantId);

    /**
     * Find upcoming appointments for a tenant within a date range.
     */
    @Query("""
        SELECT a FROM Appointment a
        WHERE a.tenantId = :tenantId
        AND a.timeSlot.start >= :startDate
        AND a.timeSlot.start < :endDate
        AND a.status IN ('SCHEDULED', 'CONFIRMED', 'RESCHEDULED')
        ORDER BY a.timeSlot.start ASC
        """)
    List<Appointment> findUpcomingAppointments(
            @Param("tenantId") UUID tenantId,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate
    );

    /**
     * Find appointments by customer phone blind index for a tenant.
     */
    List<Appointment> findByTenantIdAndCustomerPhoneIndex(UUID tenantId, String customerPhoneIndex);

    /**
     * Find appointments by calendar event ID for a tenant.
     */
    Optional<Appointment> findByTenantIdAndCalendarEventId(UUID tenantId, String calendarEventId);

    /**
     * Check if a time slot has any conflicting appointments.
     */
    @Query("""
        SELECT CASE WHEN COUNT(a) > 0 THEN true ELSE false END
        FROM Appointment a
        WHERE a.tenantId = :tenantId
        AND a.status IN ('SCHEDULED', 'CONFIRMED', 'RESCHEDULED')
        AND (
            (a.timeSlot.start < :endTime AND a.timeSlot.start >= :startTime)
            OR (:startTime < a.timeSlot.start AND :startTime >= a.timeSlot.start)
        )
        """)
    boolean hasConflictingAppointment(
            @Param("tenantId") UUID tenantId,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime
    );

    /**
     * Count appointments by tenant and status.
     */
    long countByTenantIdAndStatus(UUID tenantId, AppointmentStatus status);

    /**
     * Find appointments that should be marked as no-show
     * (past appointments that are still in SCHEDULED or CONFIRMED status).
     */
    @Query("""
        SELECT a FROM Appointment a
        WHERE a.tenantId = :tenantId
        AND a.timeSlot.start < :currentTime
        AND a.status IN ('SCHEDULED', 'CONFIRMED')
        """)
    List<Appointment> findPotentialNoShows(
            @Param("tenantId") UUID tenantId,
            @Param("currentTime") LocalDateTime currentTime
    );
}
