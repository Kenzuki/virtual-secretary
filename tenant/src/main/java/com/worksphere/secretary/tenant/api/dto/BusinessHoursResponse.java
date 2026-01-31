package com.worksphere.secretary.tenant.api.dto;

import java.time.DayOfWeek;
import java.time.LocalTime;

/**
 * Response DTO for business hours.
 */
public record BusinessHoursResponse(
        String id,
        DayOfWeek dayOfWeek,
        LocalTime openTime,
        LocalTime closeTime,
        boolean closed
) {
}