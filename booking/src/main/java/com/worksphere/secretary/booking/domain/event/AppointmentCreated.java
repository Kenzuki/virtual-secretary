package com.worksphere.secretary.booking.domain.event;

import com.worksphere.secretary.booking.domain.model.ServiceType;
import com.worksphere.secretary.booking.domain.model.TimeSlot;
import com.worksphere.secretary.domain.core.DomainEvent;

import java.util.UUID;

/**
 * Domain event raised when a new appointment is created.
 */
public class AppointmentCreated extends DomainEvent {
    private final UUID appointmentId;
    private final UUID tenantId;
    private final UUID customerId;
    private final ServiceType serviceType;
    private final TimeSlot timeSlot;

    public AppointmentCreated(
            UUID appointmentId,
            UUID tenantId,
            UUID customerId,
            ServiceType serviceType,
            TimeSlot timeSlot) {
        super();
        this.appointmentId = appointmentId;
        this.tenantId = tenantId;
        this.customerId = customerId;
        this.serviceType = serviceType;
        this.timeSlot = timeSlot;
    }

    public UUID getAppointmentId() {
        return appointmentId;
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public ServiceType getServiceType() {
        return serviceType;
    }

    public TimeSlot getTimeSlot() {
        return timeSlot;
    }
}
