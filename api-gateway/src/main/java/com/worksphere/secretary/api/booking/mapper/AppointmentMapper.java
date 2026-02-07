package com.worksphere.secretary.api.booking.mapper;

import com.worksphere.secretary.api.booking.dto.*;
import com.worksphere.secretary.booking.domain.model.Appointment;
import com.worksphere.secretary.booking.domain.model.ServiceType;
import com.worksphere.secretary.booking.domain.model.TimeSlot;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

/**
 * Mapper for converting Appointment domain models to DTOs.
 */
@Component
public class AppointmentMapper {

    /**
     * Converts an Appointment entity to AppointmentResponse DTO.
     */
    public AppointmentResponse toResponse(Appointment appointment) {
        return new AppointmentResponse(
                appointment.getId(),
                appointment.getTenantId(),
                appointment.getCustomerId(),
                toServiceTypeDto(appointment.getServiceType()),
                toTimeSlotDto(appointment.getTimeSlot()),
                appointment.getStatus().name(),
                appointment.getCustomerName(),
                appointment.getCustomerPhone(),
                appointment.getCustomerEmail(),
                appointment.getNotes(),
                appointment.getCancellationReason(),
                appointment.getSourceCallId(),
                appointment.getCalendarEventId(),
                appointment.getCreatedAt(),
                appointment.getUpdatedAt()
        );
    }

    /**
     * Converts a Page of Appointments to PagedAppointmentResponse.
     */
    public PagedAppointmentResponse toPagedResponse(Page<Appointment> page) {
        return new PagedAppointmentResponse(
                page.getContent().stream()
                        .map(this::toResponse)
                        .toList(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.getSize(),
                page.getNumber()
        );
    }

    /**
     * Converts ServiceType value object to ServiceTypeDto.
     */
    private ServiceTypeDto toServiceTypeDto(ServiceType serviceType) {
        return new ServiceTypeDto(
                serviceType.name(),
                serviceType.getDurationMinutes()
        );
    }

    /**
     * Converts TimeSlot value object to TimeSlotDto with computed end time.
     */
    private TimeSlotDto toTimeSlotDto(TimeSlot timeSlot) {
        return new TimeSlotDto(
                timeSlot.start(),
                timeSlot.getDurationMinutes(),
                timeSlot.end()
        );
    }
}
