package com.worksphere.secretary.knowledge.application;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.knowledge.api.dto.BulkImportRequest;
import com.worksphere.secretary.knowledge.api.dto.BulkImportResponse;
import com.worksphere.secretary.knowledge.api.dto.CreateKnowledgeEntryRequest;
import com.worksphere.secretary.knowledge.api.dto.UpdateKnowledgeEntryRequest;
import com.worksphere.secretary.knowledge.api.mapper.KnowledgeMapper;
import com.worksphere.secretary.knowledge.domain.Embedding;
import com.worksphere.secretary.knowledge.domain.EmbeddingService;
import com.worksphere.secretary.knowledge.domain.EmbeddingType;
import com.worksphere.secretary.knowledge.domain.KnowledgeCategory;
import com.worksphere.secretary.knowledge.domain.KnowledgeEntry;
import com.worksphere.secretary.knowledge.infrastructure.embedding.TenantEmbeddingRateLimiter;
import com.worksphere.secretary.knowledge.infrastructure.persistence.KnowledgeRepository;
import com.worksphere.secretary.domain.exception.ValidationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Application service for knowledge entry management (CRUD operations).
 */
@Service
public class KnowledgeManagementService {
    private static final Logger log = LoggerFactory.getLogger(KnowledgeManagementService.class);

    private final KnowledgeRepository knowledgeRepository;
    private final KnowledgeMapper knowledgeMapper;
    private final EmbeddingService embeddingService;
    private final Optional<TenantEmbeddingRateLimiter> embeddingRateLimiter;

    public KnowledgeManagementService(
            KnowledgeRepository knowledgeRepository,
            KnowledgeMapper knowledgeMapper,
            EmbeddingService embeddingService,
            Optional<TenantEmbeddingRateLimiter> embeddingRateLimiter
    ) {
        this.knowledgeRepository = knowledgeRepository;
        this.knowledgeMapper = knowledgeMapper;
        this.embeddingService = embeddingService;
        this.embeddingRateLimiter = embeddingRateLimiter;
    }

    private boolean isRateLimited(TenantId tenantId, long tokens) {
        return embeddingRateLimiter
                .map(limiter -> !limiter.tryConsume(tenantId.value(), tokens))
                .orElse(false);
    }

    /**
     * Creates a new knowledge entry.
     */
    @Transactional
    public Result<KnowledgeEntry> createKnowledgeEntry(
            TenantId tenantId,
            CreateKnowledgeEntryRequest request
    ) {
        try {
            KnowledgeEntry entry = knowledgeMapper.toEntity(request, tenantId);

            // Generate embedding for semantic search
            String textForEmbedding = request.question() + " " + request.answer();
            if (isRateLimited(tenantId, 1)) {
                log.warn("Rate limit exceeded for tenant {}: skipping embedding for entry {}. " +
                         "Entry will be saved without embedding (text search only).",
                         tenantId, entry.getId());
            } else {
                Result<Embedding> embeddingResult = embeddingService.generateEmbedding(
                        textForEmbedding,
                        EmbeddingType.DOCUMENT
                );

                if (embeddingResult.isSuccess()) {
                    entry.setEmbedding(embeddingResult.getValue().orElseThrow(), embeddingService.getModelName());
                    log.debug("Generated embedding for knowledge entry: {} using model: {}",
                            entry.getId(), embeddingService.getModelName());
                } else {
                    // Graceful fallback: log warning but don't fail operation
                    log.warn("Failed to generate embedding for knowledge entry {}: {}. " +
                             "Entry will be saved without embedding (text search only).",
                             entry.getId(), embeddingResult.getError().orElse("Unknown error"));
                }
            }

            knowledgeRepository.save(entry);

            log.info("Created knowledge entry {} for tenant {} (hasEmbedding={}): {}",
                    entry.getId(), tenantId, entry.hasEmbedding(), request.question());

            return Result.success(entry);
        } catch (ValidationException e) {
            log.warn("Validation failed creating knowledge entry for tenant {}: {}", tenantId, e.getMessage());
            return Result.failure("Validation error: " + e.getMessage());
        } catch (DataAccessException e) {
            log.error("Failed to create knowledge entry for tenant {}: {}", tenantId, e.getMessage());
            return Result.failure("Failed to create knowledge entry: " + e.getMessage());
        }
    }

    /**
     * Updates an existing knowledge entry.
     */
    @Transactional
    public Result<KnowledgeEntry> updateKnowledgeEntry(
            TenantId tenantId,
            UUID entryId,
            UpdateKnowledgeEntryRequest request
    ) {
        Optional<KnowledgeEntry> entryOpt = knowledgeRepository.findById(entryId);

        if (entryOpt.isEmpty()) {
            return Result.failure("Knowledge entry not found: " + entryId);
        }

        KnowledgeEntry entry = entryOpt.get();

        // Verify tenant ownership
        if (!entry.getTenantId().value().equals(tenantId.value())) {
            log.warn("Attempted to update knowledge entry {} by unauthorized tenant {}",
                    entryId, tenantId);
            return Result.failure("Unauthorized access to knowledge entry");
        }

        try {
            // Determine content change by comparing request values against current entity
            // BEFORE mapper runs — avoids implicit dependency on mapper side-effects.
            // Mirrors mapper's own null/blank guard so only real content changes trigger re-embedding.
            boolean contentChanged =
                    (request.question() != null && !request.question().isBlank()
                            && !request.question().trim().equals(entry.getQuestion())) ||
                    (request.answer() != null && !request.answer().isBlank()
                            && !request.answer().trim().equals(entry.getAnswer()));

            knowledgeMapper.updateEntityFromRequest(request, entry);

            if (contentChanged) {
                // Regenerate embedding with new content
                String textForEmbedding = entry.getQuestion() + " " + entry.getAnswer();
                if (isRateLimited(tenantId, 1)) {
                    log.warn("Rate limit exceeded for tenant {}: skipping embedding regeneration for entry {}. " +
                             "Entry will keep old embedding state.",
                             tenantId, entryId);
                } else {
                    Result<Embedding> embeddingResult = embeddingService.generateEmbedding(
                            textForEmbedding,
                            EmbeddingType.DOCUMENT
                    );

                    if (embeddingResult.isSuccess()) {
                        entry.setEmbedding(embeddingResult.getValue().orElseThrow(), embeddingService.getModelName());
                        log.debug("Regenerated embedding for updated knowledge entry: {} using model: {}",
                                entryId, embeddingService.getModelName());
                    } else {
                        log.warn("Failed to regenerate embedding for knowledge entry {}: {}. " +
                                 "Entry will keep old embedding state.",
                                 entryId, embeddingResult.getError().orElse("Unknown error"));
                    }
                }
            } else {
                log.debug("Content unchanged for knowledge entry {}, skipping embedding regeneration", entryId);
            }

            knowledgeRepository.save(entry);

            log.info("Updated knowledge entry {} for tenant {} (contentChanged={}, hasEmbedding={})",
                    entryId, tenantId, contentChanged, entry.hasEmbedding());

            return Result.success(entry);
        } catch (ValidationException e) {
            log.warn("Validation failed updating knowledge entry {}: {}", entryId, e.getMessage());
            return Result.failure("Validation error: " + e.getMessage());
        } catch (DataAccessException e) {
            log.error("Failed to update knowledge entry {}: {}", entryId, e.getMessage());
            return Result.failure("Failed to update knowledge entry: " + e.getMessage());
        }
    }

    /**
     * Deletes a knowledge entry.
     */
    @Transactional
    public Result<Void> deleteKnowledgeEntry(TenantId tenantId, UUID entryId) {
        Optional<KnowledgeEntry> entryOpt = knowledgeRepository.findById(entryId);

        if (entryOpt.isEmpty()) {
            return Result.failure("Knowledge entry not found: " + entryId);
        }

        KnowledgeEntry entry = entryOpt.get();

        // Verify tenant ownership
        if (!entry.getTenantId().value().equals(tenantId.value())) {
            log.warn("Attempted to delete knowledge entry {} by unauthorized tenant {}",
                    entryId, tenantId);
            return Result.failure("Unauthorized access to knowledge entry");
        }

        knowledgeRepository.delete(entry);

        log.info("Deleted knowledge entry {} for tenant {}", entryId, tenantId);

        return Result.success(null);
    }

    /**
     * Gets a knowledge entry by ID.
     */
    @Transactional(readOnly = true)
    public Optional<KnowledgeEntry> getKnowledgeEntry(TenantId tenantId, UUID entryId) {
        return knowledgeRepository.findById(entryId)
                .filter(entry -> entry.getTenantId().value().equals(tenantId.value()));
    }

    /**
     * Gets all knowledge entries for a tenant.
     */
    @Transactional(readOnly = true)
    public Page<KnowledgeEntry> getAllKnowledgeEntries(TenantId tenantId, Pageable pageable) {
        return knowledgeRepository.findByTenantId(tenantId.value(), pageable);
    }

    /**
     * Gets all active knowledge entries for a tenant.
     */
    @Transactional(readOnly = true)
    public List<KnowledgeEntry> getActiveKnowledgeEntries(TenantId tenantId) {
        return knowledgeRepository.findByTenantIdAndIsActiveTrue(tenantId.value());
    }

    /**
     * Gets knowledge entries by category.
     */
    @Transactional(readOnly = true)
    public List<KnowledgeEntry> getByCategory(TenantId tenantId, KnowledgeCategory category) {
        return knowledgeRepository.findByTenantIdAndCategoryAndIsActiveTrue(
                tenantId.value(),
                category.value()
        );
    }

    /**
     * Activates a knowledge entry.
     */
    @Transactional
    public Result<KnowledgeEntry> activateEntry(TenantId tenantId, UUID entryId) {
        Optional<KnowledgeEntry> entryOpt = knowledgeRepository.findById(entryId);

        if (entryOpt.isEmpty()) {
            return Result.failure("Knowledge entry not found: " + entryId);
        }

        KnowledgeEntry entry = entryOpt.get();

        // Verify tenant ownership
        if (!entry.getTenantId().value().equals(tenantId.value())) {
            return Result.failure("Unauthorized access to knowledge entry");
        }

        entry.activate();
        knowledgeRepository.save(entry);

        log.info("Activated knowledge entry {} for tenant {}", entryId, tenantId);

        return Result.success(entry);
    }

    /**
     * Deactivates a knowledge entry.
     */
    @Transactional
    public Result<KnowledgeEntry> deactivateEntry(TenantId tenantId, UUID entryId) {
        Optional<KnowledgeEntry> entryOpt = knowledgeRepository.findById(entryId);

        if (entryOpt.isEmpty()) {
            return Result.failure("Knowledge entry not found: " + entryId);
        }

        KnowledgeEntry entry = entryOpt.get();

        // Verify tenant ownership
        if (!entry.getTenantId().value().equals(tenantId.value())) {
            return Result.failure("Unauthorized access to knowledge entry");
        }

        entry.deactivate();
        knowledgeRepository.save(entry);

        log.info("Deactivated knowledge entry {} for tenant {}", entryId, tenantId);

        return Result.success(entry);
    }

    /**
     * Bulk imports knowledge entries.
     * Processes all entries and returns success/failure statistics.
     */
    @Transactional
    public BulkImportResponse bulkImport(TenantId tenantId, BulkImportRequest request) {
        List<BulkImportResponse.ImportError> errors = new ArrayList<>();
        int successCount = 0;

        log.info("Starting bulk import of {} entries for tenant {}",
                request.entries().size(), tenantId);

        // Phase 1: Create entities without embeddings
        List<KnowledgeEntry> entries = new ArrayList<>();
        List<String> textsForEmbedding = new ArrayList<>();
        List<Integer> validIndices = new ArrayList<>();

        for (int i = 0; i < request.entries().size(); i++) {
            CreateKnowledgeEntryRequest entryRequest = request.entries().get(i);
            try {
                KnowledgeEntry entry = knowledgeMapper.toEntity(entryRequest, tenantId);
                entries.add(entry);
                textsForEmbedding.add(entryRequest.question() + " " + entryRequest.answer());
                validIndices.add(i);
            } catch (Exception e) {
                errors.add(new BulkImportResponse.ImportError(
                        i,
                        entryRequest.question(),
                        "Failed to create: " + e.getMessage()
                ));
            }
        }

        // Phase 2: Batch generate embeddings
        Set<Integer> embeddingFailedIndices = new HashSet<>();
        if (!textsForEmbedding.isEmpty() && isRateLimited(tenantId, textsForEmbedding.size())) {
            log.warn("Rate limit exceeded for tenant {}: skipping all {} embeddings in bulk import. " +
                     "Entries will be saved without embeddings (text search only).",
                     tenantId, textsForEmbedding.size());
        } else if (!textsForEmbedding.isEmpty()) {
            Result<Embedding[]> embeddingsResult = embeddingService.generateEmbeddings(
                    textsForEmbedding.toArray(new String[0]),
                    EmbeddingType.DOCUMENT
            );

            if (embeddingsResult.isSuccess()) {
                Embedding[] embeddings = embeddingsResult.getValue().orElseThrow();
                String modelName = embeddingService.getModelName();
                for (int i = 0; i < entries.size(); i++) {
                    entries.get(i).setEmbedding(embeddings[i], modelName);
                }
                log.info("Batch generated {} embeddings for bulk import using model: {}",
                        embeddings.length, modelName);
            } else {
                // Fallback: individual generation
                log.warn("Batch embedding failed: {}. Falling back to individual generation.",
                         embeddingsResult.getError().orElse("Unknown error"));

                String modelName = embeddingService.getModelName();
                for (int i = 0; i < entries.size(); i++) {
                    Result<Embedding> singleResult = embeddingService.generateEmbedding(
                            textsForEmbedding.get(i),
                            EmbeddingType.DOCUMENT
                    );
                    if (singleResult.isSuccess()) {
                        entries.get(i).setEmbedding(singleResult.getValue().orElseThrow(), modelName);
                    } else {
                        String errorMessage = singleResult.getError().orElse("Unknown error");
                        log.warn("Individual embedding failed for entry at index {}: {}", validIndices.get(i), errorMessage);
                        embeddingFailedIndices.add(i);
                        errors.add(new BulkImportResponse.ImportError(
                                validIndices.get(i),
                                entries.get(i).getQuestion(),
                                "Embedding generation failed: " + errorMessage
                        ));
                    }
                }
            }
        }

        // Phase 3: Save all entries (skip those with embedding failures)
        for (int i = 0; i < entries.size(); i++) {
            if (embeddingFailedIndices.contains(i)) continue;
            try {
                knowledgeRepository.save(entries.get(i));
                successCount++;
            } catch (Exception e) {
                errors.add(new BulkImportResponse.ImportError(
                        validIndices.get(i),
                        entries.get(i).getQuestion(),
                        "Failed to save: " + e.getMessage()
                ));
            }
        }

        int totalRequested = request.entries().size();
        int failureCount = totalRequested - successCount;

        log.info("Bulk import completed for tenant {}: {} succeeded, {} failed",
                tenantId, successCount, failureCount);

        return new BulkImportResponse(totalRequested, successCount, failureCount, errors);
    }
}
