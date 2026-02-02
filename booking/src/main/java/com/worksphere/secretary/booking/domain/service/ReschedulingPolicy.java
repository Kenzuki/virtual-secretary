package com.worksphere.secretary.booking.domain.service;

import com.worksphere.secretary.booking.domain.model.Appointment;
import com.worksphere.secretary.booking.domain.model.TimeSlot;
import com.worksphere.secretary.domain.core.Result;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Domain service encapsulating the business rules for rescheduling appointments.
 */
public class ReschedulingPolicy {

    private final Duration minimumNoticeBeforeAppointment;
    private final Duration maximumAdvanceBooking;

    public ReschedulingPolicy() {
        // Default policy: 24 hours minimum notice, 90 days maximum advance booking
        this(Duration.ofHours(24), Duration.ofDays(90));
    }

    public ReschedulingPolicy(Duration minimumNoticeBeforeAppointment, Duration maximumAdvanceBooking) {
        this.minimumNoticeBeforeAppointment = minimumNoticeBeforeAppointment;
        this.maximumAdvanceBooking = maximumAdvanceBooking;
    }

    /**
     * Validates if rescheduling to the new time slot is allowed according to business rules.
     *
     * @param appointment The appointment to reschedule
     * @param newTimeSlot The proposed new time slot
     * @param checker     Availability checker to verify slot availability
     * @return Result indicating success or failure with reason
     */
    public Result<Void> validateReschedule(
            Appointment appointment,
            TimeSlot newTimeSlot,
            AvailabilityChecker checker) {

        // Check if new time slot is in the past
        if (newTimeSlot.start().isBefore(LocalDateTime.now())) {
            return Result.failure("Cannot reschedule to a past time");
        }

        // Check minimum notice requirement
        Duration timeUntilNewAppointment = Duration.between(LocalDateTime.now(), newTimeSlot.start());
        if (timeUntilNewAppointment.compareTo(minimumNoticeBeforeAppointment) < 0) {
            return Result.failure(
                    "Rescheduling requires at least " + minimumNoticeBeforeAppointment.toHours() +
                            " hours notice before the appointment");
        }

        // Check maximum advance booking
        if (timeUntilNewAppointment.compareTo(maximumAdvanceBooking) > 0) {
            return Result.failure(
                    "Cannot book more than " + maximumAdvanceBooking.toDays() + " days in advance");
        }

        // Check if new slot is available
        if (!checker.isAvailable(appointment.getTenantId(), newTimeSlot, appointment.getServiceType())) {
            return Result.failure("The requested time slot is not available");
        }

        // Check if new slot is within business hours
        if (!checker.isWithinBusinessHours(appointment.getTenantId(), newTimeSlot)) {
            return Result.failure("The requested time slot is outside business hours");
        }

        return Result.success(null);
    }

    /**
     * Checks if the appointment can still be rescheduled based on time constraints.
     *
     * @param appointment The appointment to check
     * @return true if rescheduling is still allowed, false otherwise
     */
    public boolean canBeRescheduled(Appointment appointment) {
        if (!appointment.isActive()) {
            return false;
        }

        Duration timeUntilAppointment = Duration.between(
                LocalDateTime.now(),
                appointment.getTimeSlot().start()
        );

        return timeUntilAppointment.compareTo(minimumNoticeBeforeAppointment) >= 0;
    }

    public Duration getMinimumNoticeBeforeAppointment() {
        return minimumNoticeBeforeAppointment;
    }

    public Duration getMaximumAdvanceBooking() {
        return maximumAdvanceBooking;
    }
}
