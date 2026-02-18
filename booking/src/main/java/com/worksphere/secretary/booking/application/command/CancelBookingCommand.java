package com.worksphere.secretary.booking.application.command;

import java.util.Objects;
import java.util.UUID;

/**
 * Command to cancel an existing appointment.
 * Contains the appointment ID and optional cancellation reason.
 */
public record CancelBookingCommand(
        UUID tenantId,
        UUID appointmentId,
        String reason
) {
    public CancelBookingCommand {
        Objects.requireNonNull(tenantId, "TenantId cannot be null");
        Objects.requireNonNull(appointmentId, "AppointmentId cannot be null");
    }

    public CancelBookingCommand(UUID tenantId, UUID appointmentId) {
        this(tenantId, appointmentId, "Cancelled by customer");
    }
}
