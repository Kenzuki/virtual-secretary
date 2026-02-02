package com.worksphere.secretary.booking.domain.model;

/**
 * Enum representing the status of an appointment.
 * Status transitions follow business rules enforced in the Appointment aggregate.
 */
public enum AppointmentStatus {
    /**
     * Appointment has been scheduled and is pending.
     */
    SCHEDULED,

    /**
     * Appointment has been confirmed by the customer.
     */
    CONFIRMED,

    /**
     * Appointment has been rescheduled to a different time slot.
     */
    RESCHEDULED,

    /**
     * Appointment has been cancelled by either party.
     */
    CANCELLED,

    /**
     * Appointment has been completed.
     */
    COMPLETED,

    /**
     * Customer did not show up for the appointment.
     */
    NO_SHOW
}
