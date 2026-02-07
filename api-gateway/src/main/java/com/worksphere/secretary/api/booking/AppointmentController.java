package com.worksphere.secretary.api.booking;

import com.worksphere.secretary.api.booking.dto.*;
import com.worksphere.secretary.api.booking.mapper.AppointmentMapper;
import com.worksphere.secretary.booking.application.BookingApplicationService;
import com.worksphere.secretary.booking.application.command.CancelBookingCommand;
import com.worksphere.secretary.booking.application.command.ConfirmBookingCommand;
import com.worksphere.secretary.booking.application.command.RescheduleBookingCommand;
import com.worksphere.secretary.booking.domain.model.Appointment;
import com.worksphere.secretary.booking.domain.model.AppointmentStatus;
import com.worksphere.secretary.booking.domain.model.TimeSlot;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.infrastructure.security.ApiKeyPrincipal;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * REST controller for appointment management (Admin Panel API).
 */
@RestController
@RequestMapping("/api/appointments")
public class AppointmentController {

    private static final Logger log = LoggerFactory.getLogger(AppointmentController.class);

    private final BookingApplicationService bookingService;
    private final AppointmentMapper appointmentMapper;

    public AppointmentController(
            BookingApplicationService bookingService,
            AppointmentMapper appointmentMapper) {
        this.bookingService = bookingService;
        this.appointmentMapper = appointmentMapper;
    }

    /**
     * List appointments with pagination and filtering.
     * <p>
     * GET /api/appointments?page=0&size=20&status=SCHEDULED&startDate=2024-01-01T00:00:00&customerPhone=+1234567890
     */
    @GetMapping
    public ResponseEntity<PagedAppointmentResponse> listAppointments(
            Authentication authentication,
            AppointmentFilterRequest filterRequest
    ) {
        UUID tenantId = extractTenantId(authentication);
        if (tenantId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        log.debug("Listing appointments for tenant {} (page={}, size={})",
                tenantId, filterRequest.page(), filterRequest.size());

        // Parse filters
        Optional<AppointmentStatus> statusFilter = Optional.empty();
        if (filterRequest.status() != null && !filterRequest.status().isBlank()) {
            try {
                statusFilter = Optional.of(AppointmentStatus.valueOf(filterRequest.status().toUpperCase()));
            } catch (IllegalArgumentException e) {
                log.warn("Invalid status filter: {}", filterRequest.status());
                return ResponseEntity.badRequest().build();
            }
        }

        Optional<LocalDateTime> startDateFilter = Optional.empty();
        Optional<LocalDateTime> endDateFilter = Optional.empty();
        if (filterRequest.startDate() != null && !filterRequest.startDate().isBlank()) {
            try {
                startDateFilter = Optional.of(LocalDateTime.parse(filterRequest.startDate()));
            } catch (Exception e) {
                log.warn("Invalid start date format: {}", filterRequest.startDate());
                return ResponseEntity.badRequest().build();
            }
        }
        if (filterRequest.endDate() != null && !filterRequest.endDate().isBlank()) {
            try {
                endDateFilter = Optional.of(LocalDateTime.parse(filterRequest.endDate()));
            } catch (Exception e) {
                log.warn("Invalid end date format: {}", filterRequest.endDate());
                return ResponseEntity.badRequest().build();
            }
        }

        Pageable pageable = PageRequest.of(filterRequest.page(), filterRequest.size());

        // Fetch appointments based on filters
        Page<Appointment> appointments;

        if (startDateFilter.isPresent() && endDateFilter.isPresent()) {
            // Date range filter takes precedence
            appointments = bookingService.findAppointmentsByDateRange(
                    tenantId,
                    startDateFilter.get(),
                    endDateFilter.get(),
                    pageable
            );
        } else if (statusFilter.isPresent()) {
            // Status filter
            appointments = bookingService.findAppointmentsByTenantAndStatus(
                    tenantId,
                    statusFilter.get(),
                    pageable
            );
        } else {
            // No filters, return all
            appointments = bookingService.findAppointmentsByTenant(tenantId, pageable);
        }

        PagedAppointmentResponse response = appointmentMapper.toPagedResponse(appointments);
        return ResponseEntity.ok(response);
    }

    /**
     * Get single appointment by ID.
     * <p>
     * GET /api/appointments/{id}
     */
    @GetMapping("/{id}")
    public ResponseEntity<AppointmentResponse> getAppointment(
            Authentication authentication,
            @PathVariable String id
    ) {
        UUID tenantId = extractTenantId(authentication);
        if (tenantId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        log.debug("Getting appointment {} for tenant {}", id, tenantId);

        UUID appointmentId;
        try {
            appointmentId = UUID.fromString(id);
        } catch (IllegalArgumentException e) {
            log.warn("Invalid appointment ID format: {}", id);
            return ResponseEntity.badRequest().build();
        }

        Optional<Appointment> appointmentOpt = bookingService.findAppointmentById(appointmentId);

        if (appointmentOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Appointment appointment = appointmentOpt.get();

        // Verify tenant ownership
        if (!appointment.getTenantId().equals(tenantId)) {
            log.warn("Tenant {} attempted to access appointment {} from tenant {}",
                    tenantId, appointmentId, appointment.getTenantId());
            return ResponseEntity.notFound().build();
        }

        AppointmentResponse response = appointmentMapper.toResponse(appointment);
        return ResponseEntity.ok(response);
    }

    /**
     * Reschedule an appointment.
     * <p>
     * PATCH /api/appointments/{id}/reschedule
     */
    @PatchMapping("/{id}/reschedule")
    public ResponseEntity<AppointmentResponse> rescheduleAppointment(
            Authentication authentication,
            @PathVariable String id,
            @Valid @RequestBody RescheduleAppointmentRequest request
    ) {
        UUID tenantId = extractTenantId(authentication);
        if (tenantId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        log.info("Rescheduling appointment {} for tenant {}", id, tenantId);

        UUID appointmentId;
        try {
            appointmentId = UUID.fromString(id);
        } catch (IllegalArgumentException e) {
            log.warn("Invalid appointment ID format: {}", id);
            return ResponseEntity.badRequest().build();
        }

        // Verify tenant ownership
        Optional<Appointment> appointmentOpt = bookingService.findAppointmentById(appointmentId);
        if (appointmentOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Appointment appointment = appointmentOpt.get();
        if (!appointment.getTenantId().equals(tenantId)) {
            log.warn("Tenant {} attempted to reschedule appointment {} from tenant {}",
                    tenantId, appointmentId, appointment.getTenantId());
            return ResponseEntity.notFound().build();
        }

        // Create command
        TimeSlot newTimeSlot = TimeSlot.of(request.startTime(), request.durationMinutes());
        RescheduleBookingCommand command = new RescheduleBookingCommand(
                appointmentId,
                newTimeSlot,
                request.reason()
        );

        // Execute command
        Result<Appointment> result = bookingService.rescheduleBooking(command);

        if (result.isFailure()) {
            log.warn("Failed to reschedule appointment: {}", result.getError().orElse("Unknown error"));
            return ResponseEntity.badRequest().build();
        }

        Appointment rescheduled = result.getValue().orElseThrow();
        AppointmentResponse response = appointmentMapper.toResponse(rescheduled);
        return ResponseEntity.ok(response);
    }

    /**
     * Cancel an appointment.
     * <p>
     * PATCH /api/appointments/{id}/cancel
     */
    @PatchMapping("/{id}/cancel")
    public ResponseEntity<AppointmentResponse> cancelAppointment(
            Authentication authentication,
            @PathVariable String id,
            @Valid @RequestBody CancelAppointmentRequest request
    ) {
        UUID tenantId = extractTenantId(authentication);
        if (tenantId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        log.info("Cancelling appointment {} for tenant {}", id, tenantId);

        UUID appointmentId;
        try {
            appointmentId = UUID.fromString(id);
        } catch (IllegalArgumentException e) {
            log.warn("Invalid appointment ID format: {}", id);
            return ResponseEntity.badRequest().build();
        }

        // Verify tenant ownership
        Optional<Appointment> appointmentOpt = bookingService.findAppointmentById(appointmentId);
        if (appointmentOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Appointment appointment = appointmentOpt.get();
        if (!appointment.getTenantId().equals(tenantId)) {
            log.warn("Tenant {} attempted to cancel appointment {} from tenant {}",
                    tenantId, appointmentId, appointment.getTenantId());
            return ResponseEntity.notFound().build();
        }

        // Create command
        CancelBookingCommand command = new CancelBookingCommand(
                appointmentId,
                request.reason()
        );

        // Execute command
        Result<Appointment> result = bookingService.cancelBooking(command);

        if (result.isFailure()) {
            log.warn("Failed to cancel appointment: {}", result.getError().orElse("Unknown error"));
            return ResponseEntity.badRequest().build();
        }

        Appointment cancelled = result.getValue().orElseThrow();
        AppointmentResponse response = appointmentMapper.toResponse(cancelled);
        return ResponseEntity.ok(response);
    }

    /**
     * Confirm an appointment.
     * <p>
     * PATCH /api/appointments/{id}/confirm
     */
    @PatchMapping("/{id}/confirm")
    public ResponseEntity<AppointmentResponse> confirmAppointment(
            Authentication authentication,
            @PathVariable String id
    ) {
        UUID tenantId = extractTenantId(authentication);
        if (tenantId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        log.info("Confirming appointment {} for tenant {}", id, tenantId);

        UUID appointmentId;
        try {
            appointmentId = UUID.fromString(id);
        } catch (IllegalArgumentException e) {
            log.warn("Invalid appointment ID format: {}", id);
            return ResponseEntity.badRequest().build();
        }

        // Verify tenant ownership
        Optional<Appointment> appointmentOpt = bookingService.findAppointmentById(appointmentId);
        if (appointmentOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Appointment appointment = appointmentOpt.get();
        if (!appointment.getTenantId().equals(tenantId)) {
            log.warn("Tenant {} attempted to confirm appointment {} from tenant {}",
                    tenantId, appointmentId, appointment.getTenantId());
            return ResponseEntity.notFound().build();
        }

        // Create command
        ConfirmBookingCommand command = new ConfirmBookingCommand(appointmentId);

        // Execute command
        Result<Appointment> result = bookingService.confirmBooking(command);

        if (result.isFailure()) {
            log.warn("Failed to confirm appointment: {}", result.getError().orElse("Unknown error"));
            return ResponseEntity.badRequest().build();
        }

        Appointment confirmed = result.getValue().orElseThrow();
        AppointmentResponse response = appointmentMapper.toResponse(confirmed);
        return ResponseEntity.ok(response);
    }

    /**
     * Get appointment statistics for tenant.
     * <p>
     * GET /api/appointments/statistics
     */
    @GetMapping("/statistics")
    public ResponseEntity<AppointmentStatisticsResponse> getStatistics(
            Authentication authentication
    ) {
        UUID tenantId = extractTenantId(authentication);
        if (tenantId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        log.debug("Getting appointment statistics for tenant {}", tenantId);

        long total = bookingService.countAppointmentsByTenant(tenantId);

        // Upcoming: SCHEDULED, CONFIRMED, RESCHEDULED (active statuses)
        long upcoming = bookingService.countAppointmentsByTenantAndStatus(tenantId, AppointmentStatus.SCHEDULED)
                + bookingService.countAppointmentsByTenantAndStatus(tenantId, AppointmentStatus.CONFIRMED)
                + bookingService.countAppointmentsByTenantAndStatus(tenantId, AppointmentStatus.RESCHEDULED);

        long completed = bookingService.countAppointmentsByTenantAndStatus(tenantId, AppointmentStatus.COMPLETED);
        long cancelled = bookingService.countAppointmentsByTenantAndStatus(tenantId, AppointmentStatus.CANCELLED);

        AppointmentStatisticsResponse response = new AppointmentStatisticsResponse(
                total,
                upcoming,
                completed,
                cancelled
        );

        return ResponseEntity.ok(response);
    }

    private UUID extractTenantId(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof ApiKeyPrincipal principal)) {
            return null;
        }
        return UUID.fromString(principal.tenantId());
    }
}
