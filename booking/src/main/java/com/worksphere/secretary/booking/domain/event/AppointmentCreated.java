package com.worksphere.secretary.booking.domain.event;

import com.worksphere.secretary.booking.domain.model.ServiceType;
import com.worksphere.secretary.booking.domain.model.TimeSlot;
import com.worksphere.secretary.domain.core.DomainEvent;

import java.util.UUID;

/**
 * Domain event raised when a new appointment is created.
 * Contains all data needed for SMS notifications.
 */
public class AppointmentCreated extends DomainEvent {
    private final UUID appointmentId;
    private final UUID tenantId;
    private final UUID customerId;
    private final ServiceType serviceType;
    private final TimeSlot timeSlot;
    private final String customerName;
    private final String customerPhone;

    public AppointmentCreated(
            UUID appointmentId,
            UUID tenantId,
            UUID customerId,
            ServiceType serviceType,
            TimeSlot timeSlot,
            String customerName,
            String customerPhone) {
        super();
        this.appointmentId = appointmentId;
        this.tenantId = tenantId;
        this.customerId = customerId;
        this.serviceType = serviceType;
        this.timeSlot = timeSlot;
        this.customerName = customerName;
        this.customerPhone = customerPhone;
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

    public String getCustomerName() {
        return customerName;
    }

    public String getCustomerPhone() {
        return customerPhone;
    }
}
