package com.worksphere.secretary.knowledge.application;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.knowledge.domain.Embedding;
import com.worksphere.secretary.knowledge.domain.KnowledgeCategory;
import com.worksphere.secretary.knowledge.domain.KnowledgeEntry;
import com.worksphere.secretary.knowledge.domain.KnowledgeSearchService;
import com.worksphere.secretary.knowledge.infrastructure.persistence.KnowledgeRepository;
import com.worksphere.secretary.knowledge.infrastructure.persistence.SemanticSearchResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Implementation of KnowledgeSearchService using pgvector and PostgreSQL FTS.
 */
@Service
@Transactional(readOnly = true)
public class KnowledgeSearchServiceImpl implements KnowledgeSearchService {

    private static final Logger logger = LoggerFactory.getLogger(KnowledgeSearchServiceImpl.class);
    private static final int SIMILAR_ENTRIES_FETCH_LIMIT = 10;

    private final KnowledgeRepository repository;

    public KnowledgeSearchServiceImpl(KnowledgeRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<KnowledgeSearchResult> semanticSearch(
        TenantId tenantId,
        Embedding queryEmbedding,
        int maxResults,
        double similarityThreshold
    ) {
        if (queryEmbedding == null) {
            throw new IllegalArgumentException("Query embedding cannot be null");
        }
        if (maxResults <= 0) {
            throw new IllegalArgumentException("Max results must be positive");
        }
        if (similarityThreshold < 0.0 || similarityThreshold > 1.0) {
            throw new IllegalArgumentException("Similarity threshold must be between 0.0 and 1.0");
        }

        // Convert similarity threshold to maximum distance
        // Cosine distance = 2 * (1 - cosine_similarity)
        // For similarity 0.7, max distance = 2 * (1 - 0.7) = 0.6
        double maxDistance = 2.0 * (1.0 - similarityThreshold);

        String embeddingVector = queryEmbedding.toPgVectorString();

        List<SemanticSearchResult> results = repository.findBySemanticSimilarity(
            tenantId.value(),
            embeddingVector,
            maxDistance,
            maxResults
        );

        if (results.isEmpty()) {
            return List.of();
        }

        // Build ordered id→distance map preserving HNSW sort order
        LinkedHashMap<UUID, Double> distanceById = new LinkedHashMap<>();
        for (SemanticSearchResult result : results) {
            UUID id = result.getId();
            double distance = result.getDistance();
            distanceById.put(id, distance);
        }

        // Single batch fetch — 1 IN query instead of N findById queries
        Map<UUID, KnowledgeEntry> entitiesById = repository
            .findAllById(distanceById.keySet())
            .stream()
            .collect(Collectors.toMap(KnowledgeEntry::getId, Function.identity()));

        // Reassemble in original distance order
        return distanceById.entrySet().stream()
            .filter(e -> {
                if (!entitiesById.containsKey(e.getKey())) {
                    logger.warn("Knowledge entry not found during semantic search: {}", e.getKey());
                    return false;
                }
                return true;
            })
            .map(e -> {
                double distance = e.getValue();
                double similarity = 1.0 - (distance / 2.0);
                similarity = Math.max(0.0, Math.min(1.0, similarity));
                return new KnowledgeSearchResult(entitiesById.get(e.getKey()), similarity);
            })
            .collect(Collectors.toList());
    }

    @Override
    public List<KnowledgeEntry> searchByCategory(TenantId tenantId, KnowledgeCategory category) {
        if (category == null) {
            throw new IllegalArgumentException("Category cannot be null");
        }

        return repository.findByTenantIdAndCategoryAndIsActiveTrue(
            tenantId.value(),
            category.value()
        );
    }

    @Override
    public List<KnowledgeEntry> textSearch(TenantId tenantId, String searchText, int maxResults) {
        if (searchText == null || searchText.isBlank()) {
            throw new IllegalArgumentException("Search text cannot be null or blank");
        }
        if (maxResults <= 0) {
            throw new IllegalArgumentException("Max results must be positive");
        }

        String trimmedText = searchText.trim();

        // Try full-text search first (faster and more accurate)
        try {
            List<KnowledgeEntry> results = repository.fullTextSearch(
                tenantId.value(),
                trimmedText,
                maxResults
            );

            if (!results.isEmpty()) {
                logger.debug("Full-text search returned {} results for query: {}", results.size(), trimmedText);
                return results;
            }
        } catch (Exception e) {
            logger.warn("Full-text search failed, falling back to ILIKE search", e);
        }

        // Fallback to simple ILIKE search
        String escapedText = trimmedText
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        String searchPattern = "%" + escapedText + "%";
        List<KnowledgeEntry> results = repository.simpleTextSearch(
            tenantId.value(),
            searchPattern,
            maxResults
        );

        logger.debug("Simple text search returned {} results for query: {}", results.size(), trimmedText);
        return results;
    }

    @Override
    public List<KnowledgeSearchResult> findSimilarEntries(
        TenantId tenantId,
        KnowledgeEntry entry,
        double similarityThreshold
    ) {
        if (entry == null) {
            throw new IllegalArgumentException("Entry cannot be null");
        }
        if (!entry.hasEmbedding()) {
            logger.debug("Entry has no embedding, returning empty list");
            return new ArrayList<>();
        }

        // Search for similar entries
        List<KnowledgeSearchResult> results = semanticSearch(
            tenantId,
            entry.getEmbedding(),
            SIMILAR_ENTRIES_FETCH_LIMIT, // Get more results to account for filtering
            similarityThreshold
        );

        // Exclude the original entry from results
        return results.stream()
            .filter(result -> !result.entry().getId().equals(entry.getId()))
            .collect(Collectors.toList());
    }
}
