package com.worksphere.secretary.api.booking.dto;

/**
 * DTO for service type information.
 */
public record ServiceTypeDto(
        String name,
        int durationMinutes
) {
}
