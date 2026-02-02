package com.worksphere.secretary.booking.domain.event;

import com.worksphere.secretary.domain.core.DomainEvent;

import java.util.UUID;

/**
 * Domain event raised when an appointment is marked as completed.
 */
public class AppointmentCompleted extends DomainEvent {
    private final UUID appointmentId;

    public AppointmentCompleted(UUID appointmentId) {
        super();
        this.appointmentId = appointmentId;
    }

    public UUID getAppointmentId() {
        return appointmentId;
    }
}
