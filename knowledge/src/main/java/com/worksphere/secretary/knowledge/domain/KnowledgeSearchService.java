package com.worksphere.secretary.knowledge.domain;

import com.worksphere.secretary.domain.common.TenantId;

import java.util.List;

/**
 * Domain Service for knowledge search operations.
 * Provides semantic search capabilities using vector embeddings.
 */
public interface KnowledgeSearchService {

    /**
     * Searches for knowledge entries semantically similar to the query.
     * Uses vector similarity (cosine distance) with pgvector.
     *
     * @param tenantId the tenant to search within
     * @param queryEmbedding the embedding of the search query
     * @param maxResults maximum number of results to return
     * @param similarityThreshold minimum similarity score (0.0 to 1.0)
     * @return list of search results ordered by similarity (descending)
     */
    List<KnowledgeSearchResult> semanticSearch(
        TenantId tenantId,
        Embedding queryEmbedding,
        int maxResults,
        double similarityThreshold
    );

    /**
     * Searches for knowledge entries by category.
     *
     * @param tenantId the tenant to search within
     * @param category the category to filter by
     * @return list of knowledge entries in the category
     */
    List<KnowledgeEntry> searchByCategory(TenantId tenantId, KnowledgeCategory category);

    /**
     * Searches for knowledge entries by text (question or answer).
     * Uses full-text search if available, otherwise simple LIKE.
     *
     * @param tenantId the tenant to search within
     * @param searchText the text to search for
     * @param maxResults maximum number of results
     * @return list of matching knowledge entries
     */
    List<KnowledgeEntry> textSearch(TenantId tenantId, String searchText, int maxResults);

    /**
     * Finds duplicate or highly similar knowledge entries.
     * Useful for preventing redundant entries.
     *
     * @param tenantId the tenant to search within
     * @param entry the entry to check for duplicates
     * @param similarityThreshold minimum similarity to consider as duplicate
     * @return list of potential duplicates
     */
    List<KnowledgeSearchResult> findSimilarEntries(
        TenantId tenantId,
        KnowledgeEntry entry,
        double similarityThreshold
    );

    /**
     * Value object representing a search result with similarity score.
     */
    record KnowledgeSearchResult(
        KnowledgeEntry entry,
        double similarityScore
    ) {
        public KnowledgeSearchResult {
            if (entry == null) {
                throw new IllegalArgumentException("Entry cannot be null");
            }
            if (similarityScore < 0.0 || similarityScore > 1.0) {
                throw new IllegalArgumentException(
                    "Similarity score must be between 0.0 and 1.0, got: " + similarityScore
                );
            }
        }

        public boolean isHighConfidence() {
            return similarityScore >= 0.8;
        }

        public boolean isMediumConfidence() {
            return similarityScore >= 0.6 && similarityScore < 0.8;
        }

        public boolean isLowConfidence() {
            return similarityScore < 0.6;
        }
    }
}