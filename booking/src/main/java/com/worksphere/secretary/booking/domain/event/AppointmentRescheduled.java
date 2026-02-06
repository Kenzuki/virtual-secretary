package com.worksphere.secretary.booking.domain.event;

import com.worksphere.secretary.booking.domain.model.ServiceType;
import com.worksphere.secretary.booking.domain.model.TimeSlot;
import com.worksphere.secretary.domain.core.DomainEvent;

import java.util.UUID;

/**
 * Domain event raised when an appointment is rescheduled to a new time slot.
 * Contains all data needed for SMS notifications.
 */
public class AppointmentRescheduled extends DomainEvent {
    private final UUID appointmentId;
    private final UUID tenantId;
    private final UUID customerId;
    private final ServiceType serviceType;
    private final TimeSlot oldTimeSlot;
    private final TimeSlot newTimeSlot;
    private final String customerName;
    private final String customerPhone;

    public AppointmentRescheduled(
            UUID appointmentId,
            UUID tenantId,
            UUID customerId,
            ServiceType serviceType,
            TimeSlot oldTimeSlot,
            TimeSlot newTimeSlot,
            String customerName,
            String customerPhone) {
        super();
        this.appointmentId = appointmentId;
        this.tenantId = tenantId;
        this.customerId = customerId;
        this.serviceType = serviceType;
        this.oldTimeSlot = oldTimeSlot;
        this.newTimeSlot = newTimeSlot;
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

    public TimeSlot getOldTimeSlot() {
        return oldTimeSlot;
    }

    public TimeSlot getNewTimeSlot() {
        return newTimeSlot;
    }

    public String getCustomerName() {
        return customerName;
    }

    public String getCustomerPhone() {
        return customerPhone;
    }
}
