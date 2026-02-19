package com.worksphere.secretary.knowledge.api.dto;

import com.worksphere.secretary.knowledge.api.validation.ValidJson;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request DTO for creating a new knowledge entry.
 */
public record CreateKnowledgeEntryRequest(
        @NotBlank(message = "Question is required")
        @Size(min = 5, max = 1000, message = "Question must be between 5 and 1000 characters")
        String question,

        @NotBlank(message = "Answer is required")
        @Size(min = 5, max = 5000, message = "Answer must be between 5 and 5000 characters")
        String answer,

        @NotBlank(message = "Category is required")
        @Size(max = 100, message = "Category must not exceed 100 characters")
        String category,

        @ValidJson
        String metadata
) {
}
