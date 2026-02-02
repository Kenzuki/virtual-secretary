package com.worksphere.secretary.booking.application.command;

import com.worksphere.secretary.booking.domain.model.ServiceType;
import com.worksphere.secretary.booking.domain.model.TimeSlot;

import java.util.Objects;
import java.util.UUID;

/**
 * Command to create a new booking/appointment.
 * Contains all necessary information to create a booking.
 */
public record CreateBookingCommand(
        UUID tenantId,
        UUID customerId,
        ServiceType serviceType,
        TimeSlot timeSlot,
        String customerName,
        String customerPhone,
        String customerEmail,
        String sourceCallId,
        String notes
) {
    public CreateBookingCommand {
        Objects.requireNonNull(tenantId, "TenantId cannot be null");
        Objects.requireNonNull(customerId, "CustomerId cannot be null");
        Objects.requireNonNull(serviceType, "ServiceType cannot be null");
        Objects.requireNonNull(timeSlot, "TimeSlot cannot be null");
        Objects.requireNonNull(customerName, "Customer name cannot be null");
        Objects.requireNonNull(customerPhone, "Customer phone cannot be null");
    }

    public CreateBookingCommand(
            UUID tenantId,
            UUID customerId,
            ServiceType serviceType,
            TimeSlot timeSlot,
            String customerName,
            String customerPhone,
            String customerEmail,
            String sourceCallId) {
        this(tenantId, customerId, serviceType, timeSlot, customerName, customerPhone, customerEmail, sourceCallId, null);
    }
}
