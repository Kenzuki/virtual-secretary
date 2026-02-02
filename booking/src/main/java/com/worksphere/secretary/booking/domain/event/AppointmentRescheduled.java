package com.worksphere.secretary.booking.domain.event;

import com.worksphere.secretary.booking.domain.model.TimeSlot;
import com.worksphere.secretary.domain.core.DomainEvent;

import java.util.UUID;

/**
 * Domain event raised when an appointment is rescheduled to a new time slot.
 */
public class AppointmentRescheduled extends DomainEvent {
    private final UUID appointmentId;
    private final TimeSlot oldTimeSlot;
    private final TimeSlot newTimeSlot;

    public AppointmentRescheduled(
            UUID appointmentId,
            TimeSlot oldTimeSlot,
            TimeSlot newTimeSlot) {
        super();
        this.appointmentId = appointmentId;
        this.oldTimeSlot = oldTimeSlot;
        this.newTimeSlot = newTimeSlot;
    }

    public UUID getAppointmentId() {
        return appointmentId;
    }

    public TimeSlot getOldTimeSlot() {
        return oldTimeSlot;
    }

    public TimeSlot getNewTimeSlot() {
        return newTimeSlot;
    }
}
