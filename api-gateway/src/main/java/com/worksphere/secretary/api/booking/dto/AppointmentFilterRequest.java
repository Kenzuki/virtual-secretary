package com.worksphere.secretary.api.booking.dto;

/**
 * Query parameters for filtering appointments.
 */
public record AppointmentFilterRequest(
        Integer page,
        Integer size,
        String status,
        String startDate,
        String endDate,
        String customerPhone
) {
    public AppointmentFilterRequest {
        // Provide defaults
        page = page != null ? page : 0;
        size = size != null ? size : 20;
    }
}
