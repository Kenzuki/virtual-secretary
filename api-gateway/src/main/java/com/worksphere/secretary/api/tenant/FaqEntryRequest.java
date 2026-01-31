package com.worksphere.secretary.api.tenant;

import jakarta.validation.constraints.NotBlank;

/**
 * Request DTO for FAQ entry.
 */
public record FaqEntryRequest(
        @NotBlank(message = "Question is required")
        String question,

        @NotBlank(message = "Answer is required")
        String answer
) {
}
