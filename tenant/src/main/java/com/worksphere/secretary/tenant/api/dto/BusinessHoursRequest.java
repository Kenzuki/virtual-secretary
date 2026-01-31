package com.worksphere.secretary.tenant.api.dto;

import jakarta.validation.constraints.NotNull;

import java.time.DayOfWeek;
import java.time.LocalTime;

/**
 * Request DTO for creating or updating business hours.
 */
public record BusinessHoursRequest(
        @NotNull(message = "Day of week is required")
        DayOfWeek dayOfWeek,

        LocalTime openTime,

        LocalTime closeTime,

        boolean closed
) {
    public BusinessHoursRequest {
        if (!closed && (openTime == null || closeTime == null)) {
            throw new IllegalArgumentException("Open and close times must be set for non-closed days");
        }
        if (!closed && !closeTime.isAfter(openTime)) {
            throw new IllegalArgumentException("Close time must be after open time");
        }
    }
}