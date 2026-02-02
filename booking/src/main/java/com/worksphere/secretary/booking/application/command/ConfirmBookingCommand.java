package com.worksphere.secretary.booking.application.command;

import java.util.Objects;
import java.util.UUID;

/**
 * Command to confirm an appointment.
 * Typically used when customer confirms via SMS or other channel.
 */
public record ConfirmBookingCommand(
        UUID appointmentId
) {
    public ConfirmBookingCommand {
        Objects.requireNonNull(appointmentId, "AppointmentId cannot be null");
    }
}
