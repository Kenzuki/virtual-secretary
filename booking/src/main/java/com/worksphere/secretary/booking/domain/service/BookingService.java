package com.worksphere.secretary.booking.domain.service;

import com.worksphere.secretary.booking.domain.model.*;
import com.worksphere.secretary.booking.infrastructure.security.BlindIndexService;
import com.worksphere.secretary.domain.core.Result;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Domain service orchestrating the booking process.
 * Coordinates between availability checking, policy enforcement, and appointment creation.
 */
public class BookingService {

    private final AvailabilityChecker availabilityChecker;
    private final ReschedulingPolicy reschedulingPolicy;
    private final BlindIndexService blindIndexService;

    public BookingService(
            AvailabilityChecker availabilityChecker,
            ReschedulingPolicy reschedulingPolicy,
            BlindIndexService blindIndexService) {
        this.availabilityChecker = Objects.requireNonNull(availabilityChecker);
        this.reschedulingPolicy = Objects.requireNonNull(reschedulingPolicy);
        this.blindIndexService = Objects.requireNonNull(blindIndexService);
    }

    /**
     * Creates a new appointment with availability validation.
     *
     * @param tenantId      The tenant ID
     * @param customerId    The customer ID
     * @param serviceType   The service type
     * @param timeSlot      The desired time slot
     * @param customerName  Customer's name
     * @param customerPhone Customer's phone
     * @param customerEmail Customer's email
     * @param sourceCallId  Optional source call ID
     * @return Result containing the created appointment or failure reason
     */
    public Result<Appointment> createAppointment(
            UUID tenantId,
            UUID customerId,
            ServiceType serviceType,
            TimeSlot timeSlot,
            String customerName,
            String customerPhone,
            String customerEmail,
            String sourceCallId) {

        // Validate time slot is available
        if (!availabilityChecker.isAvailable(tenantId, timeSlot, serviceType)) {
            return Result.failure("The requested time slot is not available");
        }

        // Validate time slot is within business hours
        if (!availabilityChecker.isWithinBusinessHours(tenantId, timeSlot)) {
            return Result.failure("The requested time slot is outside business hours");
        }

        // Create the appointment
        String customerPhoneIndex = blindIndexService.compute(customerPhone);
        Appointment appointment = Appointment.create(
                tenantId,
                customerId,
                serviceType,
                timeSlot,
                customerName,
                customerPhone,
                customerPhoneIndex,
                customerEmail,
                sourceCallId
        );

        return Result.success(appointment);
    }

    /**
     * Reschedules an existing appointment with policy validation.
     *
     * @param appointment The appointment to reschedule
     * @param newTimeSlot The new time slot
     * @return Result indicating success or failure
     */
    public Result<Appointment> rescheduleAppointment(
            Appointment appointment,
            TimeSlot newTimeSlot) {

        Objects.requireNonNull(appointment, "Appointment cannot be null");
        Objects.requireNonNull(newTimeSlot, "New time slot cannot be null");

        // Validate against rescheduling policy
        Result<Void> policyValidation = reschedulingPolicy.validateReschedule(
                appointment,
                newTimeSlot,
                availabilityChecker
        );

        if (policyValidation.isFailure()) {
            return Result.failure(policyValidation.getError().orElse("Rescheduling validation failed"));
        }

        // Perform the reschedule on the aggregate
        return appointment.reschedule(newTimeSlot);
    }

    /**
     * Gets available time slots for a given date and service.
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

        return availabilityChecker.getAvailableSlots(tenantId, date, serviceType);
    }

    /**
     * Checks if an appointment can be rescheduled based on policy.
     *
     * @param appointment The appointment to check
     * @return true if rescheduling is allowed, false otherwise
     */
    public boolean canReschedule(Appointment appointment) {
        return reschedulingPolicy.canBeRescheduled(appointment);
    }
}
