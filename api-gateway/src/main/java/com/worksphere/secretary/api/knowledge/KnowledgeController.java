package com.worksphere.secretary.api.knowledge;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.infrastructure.security.ApiKeyPrincipal;
import com.worksphere.secretary.knowledge.api.dto.*;
import com.worksphere.secretary.knowledge.api.mapper.KnowledgeMapper;
import com.worksphere.secretary.knowledge.application.KnowledgeManagementService;
import com.worksphere.secretary.knowledge.domain.Embedding;
import com.worksphere.secretary.knowledge.domain.EmbeddingType;
import com.worksphere.secretary.knowledge.domain.KnowledgeCategory;
import com.worksphere.secretary.knowledge.domain.KnowledgeEntry;
import com.worksphere.secretary.knowledge.domain.KnowledgeSearchService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * REST controller for knowledge entry management.
 */
@RestController
@RequestMapping("/api/knowledge")
public class KnowledgeController {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeController.class);

    private final KnowledgeManagementService knowledgeManagementService;
    private final KnowledgeSearchService knowledgeSearchService;
    private final KnowledgeMapper knowledgeMapper;
    private final com.worksphere.secretary.knowledge.domain.EmbeddingService embeddingService;

    public KnowledgeController(
            KnowledgeManagementService knowledgeManagementService,
            KnowledgeSearchService knowledgeSearchService,
            KnowledgeMapper knowledgeMapper,
            com.worksphere.secretary.knowledge.domain.EmbeddingService embeddingService
    ) {
        this.knowledgeManagementService = knowledgeManagementService;
        this.knowledgeSearchService = knowledgeSearchService;
        this.knowledgeMapper = knowledgeMapper;
        this.embeddingService = embeddingService;
    }

    /**
     * Creates a new knowledge entry.
     */
    @PostMapping
    public ResponseEntity<KnowledgeEntryResponse> createKnowledgeEntry(
            Authentication authentication,
            @Valid @RequestBody CreateKnowledgeEntryRequest request
    ) {
        TenantId tenantId = extractTenantId(authentication);
        if (tenantId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        log.info("Creating knowledge entry for tenant {}: {}", tenantId, request.question());

        Result<KnowledgeEntry> result = knowledgeManagementService.createKnowledgeEntry(
                tenantId,
                request
        );

        if (result.isFailure()) {
            log.error("Failed to create knowledge entry: {}", result.getError());
            return ResponseEntity.badRequest().build();
        }

        KnowledgeEntryResponse response = knowledgeMapper.toResponse(result.getValue().orElseThrow());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Gets a knowledge entry by ID.
     */
    @GetMapping("/{id}")
    public ResponseEntity<KnowledgeEntryResponse> getKnowledgeEntry(
            Authentication authentication,
            @PathVariable String id
    ) {
        TenantId tenantId = extractTenantId(authentication);
        if (tenantId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        log.debug("Getting knowledge entry {} for tenant {}", id, tenantId);

        UUID entryId = UUID.fromString(id);
        return knowledgeManagementService.getKnowledgeEntry(tenantId, entryId)
                .map(knowledgeMapper::toResponse)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Updates a knowledge entry.
     */
    @PutMapping("/{id}")
    public ResponseEntity<KnowledgeEntryResponse> updateKnowledgeEntry(
            Authentication authentication,
            @PathVariable String id,
            @Valid @RequestBody UpdateKnowledgeEntryRequest request
    ) {
        TenantId tenantId = extractTenantId(authentication);
        if (tenantId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        log.info("Updating knowledge entry {} for tenant {}", id, tenantId);

        UUID entryId = UUID.fromString(id);
        Result<KnowledgeEntry> result = knowledgeManagementService.updateKnowledgeEntry(
                tenantId,
                entryId,
                request
        );

        if (result.isFailure()) {
            log.error("Failed to update knowledge entry {}: {}", id, result.getError());
            return ResponseEntity.notFound().build();
        }

        KnowledgeEntryResponse response = knowledgeMapper.toResponse(result.getValue().orElseThrow());
        return ResponseEntity.ok(response);
    }

    /**
     * Deletes a knowledge entry.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteKnowledgeEntry(
            Authentication authentication,
            @PathVariable String id
    ) {
        TenantId tenantId = extractTenantId(authentication);
        if (tenantId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        log.info("Deleting knowledge entry {} for tenant {}", id, tenantId);

        UUID entryId = UUID.fromString(id);
        Result<Void> result = knowledgeManagementService.deleteKnowledgeEntry(tenantId, entryId);

        if (result.isFailure()) {
            log.error("Failed to delete knowledge entry {}: {}", id, result.getError());
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.noContent().build();
    }

    /**
     * Activates a knowledge entry.
     */
    @PatchMapping("/{id}/activate")
    public ResponseEntity<KnowledgeEntryResponse> activateKnowledgeEntry(
            Authentication authentication,
            @PathVariable String id
    ) {
        TenantId tenantId = extractTenantId(authentication);
        if (tenantId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        log.info("Activating knowledge entry {} for tenant {}", id, tenantId);

        UUID entryId = UUID.fromString(id);
        Result<KnowledgeEntry> result = knowledgeManagementService.activateEntry(tenantId, entryId);

        if (result.isFailure()) {
            log.error("Failed to activate knowledge entry {}: {}", id, result.getError());
            return ResponseEntity.notFound().build();
        }

        KnowledgeEntryResponse response = knowledgeMapper.toResponse(result.getValue().orElseThrow());
        return ResponseEntity.ok(response);
    }

    /**
     * Deactivates a knowledge entry.
     */
    @PatchMapping("/{id}/deactivate")
    public ResponseEntity<KnowledgeEntryResponse> deactivateKnowledgeEntry(
            Authentication authentication,
            @PathVariable String id
    ) {
        TenantId tenantId = extractTenantId(authentication);
        if (tenantId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        log.info("Deactivating knowledge entry {} for tenant {}", id, tenantId);

        UUID entryId = UUID.fromString(id);
        Result<KnowledgeEntry> result = knowledgeManagementService.deactivateEntry(tenantId, entryId);

        if (result.isFailure()) {
            log.error("Failed to deactivate knowledge entry {}: {}", id, result.getError());
            return ResponseEntity.notFound().build();
        }

        KnowledgeEntryResponse response = knowledgeMapper.toResponse(result.getValue().orElseThrow());
        return ResponseEntity.ok(response);
    }

    /**
     * Lists all knowledge entries for the current tenant (with pagination).
     */
    @GetMapping
    public ResponseEntity<Page<KnowledgeEntryResponse>> listKnowledgeEntries(
            Authentication authentication,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        TenantId tenantId = extractTenantId(authentication);
        if (tenantId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        log.debug("Listing knowledge entries for tenant {} (page: {}, size: {})",
                tenantId, pageable.getPageNumber(), pageable.getPageSize());

        Page<KnowledgeEntry> entries = knowledgeManagementService.getAllKnowledgeEntries(
                tenantId,
                pageable
        );

        Page<KnowledgeEntryResponse> response = entries.map(knowledgeMapper::toResponse);
        return ResponseEntity.ok(response);
    }

    /**
     * Gets knowledge entries by category.
     */
    @GetMapping("/category/{category}")
    public ResponseEntity<List<KnowledgeEntryResponse>> getByCategory(
            Authentication authentication,
            @PathVariable String category
    ) {
        TenantId tenantId = extractTenantId(authentication);
        if (tenantId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        log.debug("Getting knowledge entries by category {} for tenant {}", category, tenantId);

        KnowledgeCategory knowledgeCategory = KnowledgeCategory.of(category);
        List<KnowledgeEntry> entries = knowledgeManagementService.getByCategory(
                tenantId,
                knowledgeCategory
        );

        List<KnowledgeEntryResponse> response = entries.stream()
                .map(knowledgeMapper::toResponse)
                .toList();

        return ResponseEntity.ok(response);
    }

    /**
     * Performs text search on knowledge entries.
     */
    @GetMapping("/search")
    public ResponseEntity<List<KnowledgeEntryResponse>> textSearch(
            Authentication authentication,
            @RequestParam String q,
            @RequestParam(defaultValue = "10") int maxResults
    ) {
        TenantId tenantId = extractTenantId(authentication);
        if (tenantId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        log.debug("Text search for tenant {}: {}", tenantId, q);

        List<KnowledgeEntry> entries = knowledgeSearchService.textSearch(tenantId, q, maxResults);

        List<KnowledgeEntryResponse> response = entries.stream()
                .map(knowledgeMapper::toResponse)
                .toList();

        return ResponseEntity.ok(response);
    }

    /**
     * Finds similar knowledge entries to the given entry.
     */
    @GetMapping("/{id}/similar")
    public ResponseEntity<List<KnowledgeSearchResultResponse>> findSimilarEntries(
            Authentication authentication,
            @PathVariable String id,
            @RequestParam(defaultValue = "0.7") double threshold
    ) {
        TenantId tenantId = extractTenantId(authentication);
        if (tenantId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        log.debug("Finding similar entries for {} (tenant: {})", id, tenantId);

        UUID entryId = UUID.fromString(id);
        KnowledgeEntry entry = knowledgeManagementService.getKnowledgeEntry(tenantId, entryId)
                .orElse(null);

        if (entry == null) {
            return ResponseEntity.notFound().build();
        }

        List<KnowledgeSearchService.KnowledgeSearchResult> results =
                knowledgeSearchService.findSimilarEntries(tenantId, entry, threshold);

        List<KnowledgeSearchResultResponse> response = results.stream()
                .map(knowledgeMapper::toSearchResultResponse)
                .toList();

        return ResponseEntity.ok(response);
    }

    /**
     * Bulk imports knowledge entries.
     */
    @PostMapping("/bulk-import")
    public ResponseEntity<BulkImportResponse> bulkImport(
            Authentication authentication,
            @Valid @RequestBody BulkImportRequest request
    ) {
        TenantId tenantId = extractTenantId(authentication);
        if (tenantId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        log.info("Starting bulk import of {} entries for tenant {}",
                request.entries().size(), tenantId);

        BulkImportResponse response = knowledgeManagementService.bulkImport(tenantId, request);

        log.info("Bulk import completed: {} succeeded, {} failed",
                response.successCount(), response.failureCount());

        // Return 207 Multi-Status if there were partial failures
        if (response.failureCount() > 0 && response.successCount() > 0) {
            return ResponseEntity.status(HttpStatus.MULTI_STATUS).body(response);
        }

        // Return 400 Bad Request if all failed
        if (response.successCount() == 0) {
            return ResponseEntity.badRequest().body(response);
        }

        // Return 201 Created if all succeeded
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Performs semantic search on knowledge entries using vector embeddings.
     */
    @PostMapping("/semantic-search")
    public ResponseEntity<List<KnowledgeSearchResultResponse>> semanticSearch(
            Authentication authentication,
            @Valid @RequestBody SearchKnowledgeRequest request
    ) {
        TenantId tenantId = extractTenantId(authentication);
        if (tenantId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        log.debug("Semantic search for tenant {}: query='{}', maxResults={}, threshold={}",
                  tenantId, request.query(), request.maxResults(), request.similarityThreshold());

        // Generate embedding for query
        Result<Embedding> embeddingResult = embeddingService.generateEmbedding(
                request.query(),
                EmbeddingType.QUERY
        );

        if (embeddingResult.isFailure()) {
            log.warn("Failed to generate embedding for query '{}': {}. Returning empty results.",
                     request.query(), embeddingResult.getError().orElse("Unknown error"));
            return ResponseEntity.ok(List.of()); // Graceful: return empty, not error
        }

        Embedding queryEmbedding = embeddingResult.getValue().orElseThrow();

        // Perform semantic search
        List<KnowledgeSearchService.KnowledgeSearchResult> results =
                knowledgeSearchService.semanticSearch(
                        tenantId, queryEmbedding, request.maxResults(), request.similarityThreshold()
                );

        List<KnowledgeSearchResultResponse> response = results.stream()
                .map(knowledgeMapper::toSearchResultResponse)
                .toList();

        log.info("Semantic search for tenant {} returned {} results", tenantId, response.size());
        return ResponseEntity.ok(response);
    }

    /**
     * Helper method to extract tenant ID from authentication.
     */
    private TenantId extractTenantId(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof ApiKeyPrincipal principal)) {
            return null;
        }
        return TenantId.of(UUID.fromString(principal.tenantId()));
    }
}
