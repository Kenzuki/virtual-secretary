package com.worksphere.secretary.knowledge.api.dto;

import java.time.Instant;

/**
 * Response DTO for Knowledge Entry.
 */
public record KnowledgeEntryResponse(
        String id,
        String tenantId,
        String question,
        String answer,
        String category,
        boolean isActive,
        boolean hasEmbedding,
        String metadata,
        Instant createdAt,
        Instant updatedAt
) {
}
