package com.worksphere.secretary.booking.application.command;

import com.worksphere.secretary.booking.domain.model.TimeSlot;

import java.util.Objects;
import java.util.UUID;

/**
 * Command to reschedule an existing appointment.
 * Contains the appointment ID and the new time slot.
 */
public record RescheduleBookingCommand(
        UUID tenantId,
        UUID appointmentId,
        TimeSlot newTimeSlot,
        String reason
) {
    public RescheduleBookingCommand {
        Objects.requireNonNull(tenantId, "TenantId cannot be null");
        Objects.requireNonNull(appointmentId, "AppointmentId cannot be null");
        Objects.requireNonNull(newTimeSlot, "New time slot cannot be null");
    }

    public RescheduleBookingCommand(UUID tenantId, UUID appointmentId, TimeSlot newTimeSlot) {
        this(tenantId, appointmentId, newTimeSlot, null);
    }
}
