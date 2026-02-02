package com.worksphere.secretary.booking.domain.event;

import com.worksphere.secretary.booking.domain.model.AppointmentId;
import com.worksphere.secretary.domain.core.DomainEvent;

/**
 * Domain event raised when an appointment is marked as completed.
 */
public class AppointmentCompleted extends DomainEvent {
    private final AppointmentId appointmentId;

    public AppointmentCompleted(AppointmentId appointmentId) {
        super();
        this.appointmentId = appointmentId;
    }

    public AppointmentId getAppointmentId() {
        return appointmentId;
    }
}
