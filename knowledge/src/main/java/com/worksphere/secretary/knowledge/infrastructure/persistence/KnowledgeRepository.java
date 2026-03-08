package com.worksphere.secretary.knowledge.infrastructure.persistence;

import com.worksphere.secretary.knowledge.domain.KnowledgeEntry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Spring Data JPA repository for KnowledgeEntry.
 * Provides semantic search using pgvector and full-text search using PostgreSQL FTS.
 */
@Repository
public interface KnowledgeRepository extends JpaRepository<KnowledgeEntry, UUID> {

    /**
     * Semantic similarity search using pgvector cosine distance.
     * <p>
     * Returns entries ordered by similarity (closest first).
     * Uses HNSW index for efficient approximate nearest neighbor search.
     * <p>
     * Distance calculation: cosine distance = 1 - cosine_similarity
     * <li>Distance 0.0 = identical vectors</li>
     * <li>Distance 2.0 = opposite vectors</li>
     *
     * @param tenantId the tenant to search within
     * @param embeddingVector the query embedding as pgvector string format '[0.1,0.2,...]'
     * @param maxDistance maximum cosine distance (smaller = more similar)
     * @param limit maximum number of results
     * @return list of semantic search results ordered by distance ascending
     */
    @Query(value = """
        SELECT ke.id,
               (ke.embedding <-> CAST(:embeddingVector AS vector)) as distance
        FROM knowledge_entries ke
        WHERE ke.tenant_id = :tenantId
          AND ke.is_active = true
          AND ke.embedding IS NOT NULL
          AND (ke.embedding <-> CAST(:embeddingVector AS vector)) <= :maxDistance
        ORDER BY distance ASC
        LIMIT :limit
        """, nativeQuery = true)
    List<SemanticSearchResult> findBySemanticSimilarity(
        @Param("tenantId") UUID tenantId,
        @Param("embeddingVector") String embeddingVector,
        @Param("maxDistance") double maxDistance,
        @Param("limit") int limit
    );

    /**
     * Full-text search using PostgreSQL FTS (GIN indexes).
     * <p>
     * Searches in both question and answer fields.
     * Results are ranked by relevance using ts_rank.
     *
     * @param tenantId the tenant to search within
     * @param searchText the text to search for (plain text, not tsquery)
     * @param limit maximum number of results
     * @return list of matching entries ordered by relevance
     */
    @Query(value = """
        SELECT ke.*
        FROM knowledge_entries ke
        WHERE ke.tenant_id = :tenantId
          AND ke.is_active = true
          AND (
              to_tsvector('english', ke.question) @@ plainto_tsquery('english', :searchText)
              OR to_tsvector('english', ke.answer) @@ plainto_tsquery('english', :searchText)
          )
        ORDER BY
            ts_rank(to_tsvector('english', ke.question || ' ' || ke.answer),
                    plainto_tsquery('english', :searchText)) DESC
        LIMIT :limit
        """, nativeQuery = true)
    List<KnowledgeEntry> fullTextSearch(
        @Param("tenantId") UUID tenantId,
        @Param("searchText") String searchText,
        @Param("limit") int limit
    );

    /**
     * Simple text search using ILIKE (fallback when FTS fails).
     * <p>
     * Case-insensitive pattern matching in question or answer.
     * Less efficient than FTS but more forgiving with special characters.
     *
     * @param tenantId the tenant to search within
     * @param searchPattern the search pattern (should include % wildcards)
     * @param limit maximum number of results
     * @return list of matching entries ordered by creation date
     */
    @Query(value = """
        SELECT ke.*
        FROM knowledge_entries ke
        WHERE ke.tenant_id = :tenantId
          AND ke.is_active = true
          AND (ke.question ILIKE :searchPattern ESCAPE '\\' OR ke.answer ILIKE :searchPattern ESCAPE '\\')
        ORDER BY ke.created_at DESC
        LIMIT :limit
        """, nativeQuery = true)
    List<KnowledgeEntry> simpleTextSearch(
        @Param("tenantId") UUID tenantId,
        @Param("searchPattern") String searchPattern,
        @Param("limit") int limit
    );

    /**
     * Find entries by category (Spring Data method).
     *
     * @param tenantId the tenant to search within
     * @param category the category to filter by
     * @return list of active entries in the category
     */
    List<KnowledgeEntry> findByTenantIdAndCategoryAndIsActiveTrue(UUID tenantId, String category);

    List<KnowledgeEntry> findByTenantIdAndIsActiveTrue(UUID tenantId);

    /**
     * Find all entries for a tenant with pagination (Spring Data method).
     *
     * @param tenantId the tenant to search within
     * @param pageable pagination parameters
     * @return page of entries for the tenant
     */
    Page<KnowledgeEntry> findByTenantId(UUID tenantId, Pageable pageable);
}
