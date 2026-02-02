package com.worksphere.secretary.booking.domain.event;

import com.worksphere.secretary.domain.core.DomainEvent;

import java.util.UUID;

/**
 * Domain event raised when an appointment is confirmed by the customer.
 */
public class AppointmentConfirmed extends DomainEvent {
    private final UUID appointmentId;

    public AppointmentConfirmed(UUID appointmentId) {
        super();
        this.appointmentId = appointmentId;
    }

    public UUID getAppointmentId() {
        return appointmentId;
    }
}
