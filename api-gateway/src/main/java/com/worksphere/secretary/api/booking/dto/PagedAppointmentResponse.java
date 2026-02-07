package com.worksphere.secretary.api.booking.dto;

import java.util.List;

/**
 * Paginated list wrapper for appointments.
 */
public record PagedAppointmentResponse(
        List<AppointmentResponse> content,
        long totalElements,
        int totalPages,
        int size,
        int number
) {
}
