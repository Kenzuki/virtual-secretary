package com.worksphere.secretary.booking.infrastructure.availability;

import com.worksphere.secretary.booking.domain.model.ServiceType;
import com.worksphere.secretary.booking.domain.model.TimeSlot;
import com.worksphere.secretary.booking.domain.service.AvailabilityChecker;
import com.worksphere.secretary.booking.repository.AppointmentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Default implementation of AvailabilityChecker.
 * This is a basic implementation that will be enhanced with calendar integration.
 * <p>
 * TODO: Integrate with CalendarIntegration service for real availability checking
 * TODO: Integrate with TenantConfiguration for business hours
 */
@Component
public class DefaultAvailabilityChecker implements AvailabilityChecker {

    private static final Logger logger = LoggerFactory.getLogger(DefaultAvailabilityChecker.class);

    // Default business hours (will be replaced with tenant configuration)
    private static final LocalTime DEFAULT_OPEN_TIME = LocalTime.of(9, 0);
    private static final LocalTime DEFAULT_CLOSE_TIME = LocalTime.of(17, 0);
    private static final int DEFAULT_SLOT_DURATION_MINUTES = 30;

    private final AppointmentRepository appointmentRepository;

    public DefaultAvailabilityChecker(AppointmentRepository appointmentRepository) {
        this.appointmentRepository = appointmentRepository;
    }

    @Override
    public boolean isAvailable(UUID tenantId, TimeSlot timeSlot, ServiceType serviceType) {
        // Check if within business hours
        if (!isWithinBusinessHours(tenantId, timeSlot)) {
            logger.debug("Time slot {} is outside business hours for tenant {}", timeSlot, tenantId);
            return false;
        }

        // Check for conflicts with existing appointments
        boolean hasConflict = appointmentRepository.hasConflictingAppointment(
                tenantId,
                timeSlot.start(),
                timeSlot.end()
        );

        if (hasConflict) {
            logger.debug("Time slot {} conflicts with existing appointment for tenant {}", timeSlot, tenantId);
            return false;
        }

        return true;
    }

    @Override
    public List<TimeSlot> getAvailableSlots(UUID tenantId, LocalDate date, ServiceType serviceType) {
        logger.debug("Finding available slots for tenant {} on date {}", tenantId, date);

        List<TimeSlot> availableSlots = new ArrayList<>();

        // Skip weekends (basic rule, should come from tenant configuration)
        DayOfWeek dayOfWeek = date.getDayOfWeek();
        if (dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY) {
            logger.debug("Skipping weekend date: {}", date);
            return availableSlots;
        }

        // Generate slots for the day
        LocalDateTime currentSlotStart = LocalDateTime.of(date, DEFAULT_OPEN_TIME);
        LocalDateTime endOfDay = LocalDateTime.of(date, DEFAULT_CLOSE_TIME);

        while (currentSlotStart.plusMinutes(DEFAULT_SLOT_DURATION_MINUTES).isBefore(endOfDay)
                || currentSlotStart.plusMinutes(DEFAULT_SLOT_DURATION_MINUTES).equals(endOfDay)) {

            TimeSlot slot = TimeSlot.of(
                    currentSlotStart,
                    java.time.Duration.ofMinutes(DEFAULT_SLOT_DURATION_MINUTES)
            );

            // Check if slot is available
            if (isAvailable(tenantId, slot, serviceType)) {
                availableSlots.add(slot);
            }

            currentSlotStart = currentSlotStart.plusMinutes(DEFAULT_SLOT_DURATION_MINUTES);
        }

        logger.debug("Found {} available slots for tenant {} on date {}", availableSlots.size(), tenantId, date);
        return availableSlots;
    }

    @Override
    public boolean isWithinBusinessHours(UUID tenantId, TimeSlot timeSlot) {
        // TODO: Get business hours from TenantConfiguration
        // For now, using default hours: 9 AM - 5 PM, Monday-Friday

        LocalTime startTime = timeSlot.start().toLocalTime();
        LocalTime endTime = timeSlot.end().toLocalTime();
        DayOfWeek dayOfWeek = timeSlot.start().getDayOfWeek();

        // Check if weekend
        if (dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY) {
            return false;
        }

        // Check if within business hours
        boolean withinHours = !startTime.isBefore(DEFAULT_OPEN_TIME)
                && !endTime.isAfter(DEFAULT_CLOSE_TIME);

        if (!withinHours) {
            logger.debug("Time slot {} is outside business hours ({}:00-{}:00)",
                    timeSlot, DEFAULT_OPEN_TIME.getHour(), DEFAULT_CLOSE_TIME.getHour());
        }

        return withinHours;
    }
}
