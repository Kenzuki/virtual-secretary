package com.worksphere.secretary.api.booking.dto;

import java.time.LocalDateTime;

/**
 * DTO for time slot with computed end time.
 */
public record TimeSlotDto(
        LocalDateTime start,
        int durationMinutes,
        LocalDateTime end
) {
}
