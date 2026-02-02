package com.worksphere.secretary.booking.domain.event;

import com.worksphere.secretary.booking.domain.model.AppointmentId;
import com.worksphere.secretary.domain.core.DomainEvent;

/**
 * Domain event raised when an appointment is cancelled.
 */
public class AppointmentCancelled extends DomainEvent {
    private final AppointmentId appointmentId;
    private final String reason;

    public AppointmentCancelled(AppointmentId appointmentId, String reason) {
        super();
        this.appointmentId = appointmentId;
        this.reason = reason;
    }

    public AppointmentId getAppointmentId() {
        return appointmentId;
    }

    public String getReason() {
        return reason;
    }
}
