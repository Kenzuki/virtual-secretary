package com.worksphere.secretary.booking.domain.event;

import com.worksphere.secretary.booking.domain.model.AppointmentId;
import com.worksphere.secretary.booking.domain.model.CustomerId;
import com.worksphere.secretary.booking.domain.model.ServiceType;
import com.worksphere.secretary.booking.domain.model.TimeSlot;
import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.DomainEvent;

/**
 * Domain event raised when a new appointment is created.
 */
public class AppointmentCreated extends DomainEvent {
    private final AppointmentId appointmentId;
    private final TenantId tenantId;
    private final CustomerId customerId;
    private final ServiceType serviceType;
    private final TimeSlot timeSlot;

    public AppointmentCreated(
            AppointmentId appointmentId,
            TenantId tenantId,
            CustomerId customerId,
            ServiceType serviceType,
            TimeSlot timeSlot) {
        super();
        this.appointmentId = appointmentId;
        this.tenantId = tenantId;
        this.customerId = customerId;
        this.serviceType = serviceType;
        this.timeSlot = timeSlot;
    }

    public AppointmentId getAppointmentId() {
        return appointmentId;
    }

    public TenantId getTenantId() {
        return tenantId;
    }

    public CustomerId getCustomerId() {
        return customerId;
    }

    public ServiceType getServiceType() {
        return serviceType;
    }

    public TimeSlot getTimeSlot() {
        return timeSlot;
    }
}
