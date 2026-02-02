package com.worksphere.secretary.booking.domain.service;

import com.worksphere.secretary.booking.domain.model.ServiceType;
import com.worksphere.secretary.booking.domain.model.TimeSlot;
import com.worksphere.secretary.domain.common.TenantId;

import java.time.LocalDate;
import java.util.List;

/**
 * Domain service interface for checking time slot availability.
 * Implementation will integrate with calendar systems and business hours.
 */
public interface AvailabilityChecker {

    /**
     * Checks if a specific time slot is available for booking.
     *
     * @param tenantId    The tenant ID
     * @param timeSlot    The time slot to check
     * @param serviceType The service type
     * @return true if the slot is available, false otherwise
     */
    boolean isAvailable(TenantId tenantId, TimeSlot timeSlot, ServiceType serviceType);

    /**
     * Gets all available time slots for a given date and service.
     *
     * @param tenantId    The tenant ID
     * @param date        The date to check
     * @param serviceType The service type
     * @return List of available time slots
     */
    List<TimeSlot> getAvailableSlots(TenantId tenantId, LocalDate date, ServiceType serviceType);

    /**
     * Checks if the time slot falls within business hours.
     *
     * @param tenantId The tenant ID
     * @param timeSlot The time slot to check
     * @return true if within business hours, false otherwise
     */
    boolean isWithinBusinessHours(TenantId tenantId, TimeSlot timeSlot);
}
