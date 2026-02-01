package com.worksphere.secretary.knowledge.api.dto;

/**
 * Response DTO for semantic search results.
 */
public record KnowledgeSearchResultResponse(
        KnowledgeEntryResponse entry,
        double similarityScore,
        String confidenceLevel
) {
}
