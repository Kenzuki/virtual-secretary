package com.worksphere.secretary.booking.domain.event;

import com.worksphere.secretary.domain.core.DomainEvent;

import java.util.UUID;

/**
 * Domain event raised when an appointment is cancelled.
 */
public class AppointmentCancelled extends DomainEvent {
    private final UUID appointmentId;
    private final String reason;

    public AppointmentCancelled(UUID appointmentId, String reason) {
        super();
        this.appointmentId = appointmentId;
        this.reason = reason;
    }

    public UUID getAppointmentId() {
        return appointmentId;
    }

    public String getReason() {
        return reason;
    }
}
