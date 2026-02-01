package com.worksphere.secretary.knowledge.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

/**
 * Request DTO for semantic search.
 */
public record SearchKnowledgeRequest(
        @NotBlank(message = "Search query is required")
        String query,

        @Min(value = 1, message = "Max results must be at least 1")
        @Max(value = 100, message = "Max results must not exceed 100")
        Integer maxResults,

        @Min(value = 0, message = "Similarity threshold must be between 0 and 1")
        @Max(value = 1, message = "Similarity threshold must be between 0 and 1")
        Double similarityThreshold
) {
    public SearchKnowledgeRequest {
        if (maxResults == null) {
            maxResults = 10;
        }
        if (similarityThreshold == null) {
            similarityThreshold = 0.7;
        }
    }
}
