package com.worksphere.secretary.api.tenant;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request DTO for FAQ entry.
 */
public record FaqEntryRequest(
        @NotBlank(message = "Question is required")
        @Size(max = 255, message = "Question must not exceed 255 characters")
        String question,

        @NotBlank(message = "Answer is required")
        @Size(max = 1000, message = "Answer must not exceed 1000 characters")
        String answer
) {
}
