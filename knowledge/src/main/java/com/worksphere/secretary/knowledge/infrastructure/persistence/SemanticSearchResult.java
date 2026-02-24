package com.worksphere.secretary.knowledge.infrastructure.persistence;

import java.util.UUID;

/**
 * Spring Data projection for semantic similarity search results.
 * Column names in the native query must match getter names (case-insensitive):
 * - "id"       → getId()
 * - "distance" → getDistance()
 */
public interface SemanticSearchResult {
    UUID getId();
    double getDistance();
}
