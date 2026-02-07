package com.worksphere.secretary.api.booking.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request to cancel an appointment.
 */
public record CancelAppointmentRequest(
        @NotBlank(message = "Cancellation reason is required")
        @Size(min = 3, max = 500, message = "Reason must be between 3 and 500 characters")
        String reason
) {
}
