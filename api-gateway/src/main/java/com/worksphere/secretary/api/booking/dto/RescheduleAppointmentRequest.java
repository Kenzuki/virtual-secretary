package com.worksphere.secretary.api.booking.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

/**
 * Request to reschedule an appointment.
 */
public record RescheduleAppointmentRequest(
        @NotNull(message = "Start time is required")
        LocalDateTime startTime,

        @NotNull(message = "Duration is required")
        @Min(value = 15, message = "Duration must be at least 15 minutes")
        Integer durationMinutes,

        String reason
) {
}
