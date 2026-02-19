package com.worksphere.secretary.knowledge.api.dto;

import com.worksphere.secretary.knowledge.api.validation.ValidJson;
import jakarta.validation.constraints.Size;

/**
 * Request DTO for updating an existing knowledge entry.
 * All fields are optional - only provided fields will be updated.
 */
public record UpdateKnowledgeEntryRequest(
        @Size(min = 5, max = 1000, message = "Question must be between 5 and 1000 characters")
        String question,

        @Size(min = 5, max = 5000, message = "Answer must be between 5 and 5000 characters")
        String answer,

        @Size(max = 100, message = "Category must not exceed 100 characters")
        String category,

        @ValidJson
        String metadata
) {
}
