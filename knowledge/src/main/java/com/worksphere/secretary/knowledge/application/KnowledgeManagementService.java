package com.worksphere.secretary.knowledge.application;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.knowledge.api.dto.BulkImportRequest;
import com.worksphere.secretary.knowledge.api.dto.BulkImportResponse;
import com.worksphere.secretary.knowledge.api.dto.CreateKnowledgeEntryRequest;
import com.worksphere.secretary.knowledge.api.dto.UpdateKnowledgeEntryRequest;
import com.worksphere.secretary.knowledge.api.mapper.KnowledgeMapper;
import com.worksphere.secretary.knowledge.domain.KnowledgeCategory;
import com.worksphere.secretary.knowledge.domain.KnowledgeEntry;
import com.worksphere.secretary.knowledge.infrastructure.persistence.KnowledgeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Application service for knowledge entry management (CRUD operations).
 */
@Service
public class KnowledgeManagementService {
    private static final Logger log = LoggerFactory.getLogger(KnowledgeManagementService.class);

    private final KnowledgeRepository knowledgeRepository;
    private final KnowledgeMapper knowledgeMapper;

    public KnowledgeManagementService(
            KnowledgeRepository knowledgeRepository,
            KnowledgeMapper knowledgeMapper
    ) {
        this.knowledgeRepository = knowledgeRepository;
        this.knowledgeMapper = knowledgeMapper;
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
            knowledgeRepository.save(entry);

            log.info("Created knowledge entry {} for tenant {}: {}",
                    entry.getId(), tenantId, request.question());

            return Result.success(entry);
        } catch (Exception e) {
            log.error("Failed to create knowledge entry for tenant {}: {}",
                    tenantId, e.getMessage());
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
            knowledgeMapper.updateEntityFromRequest(request, entry);
            knowledgeRepository.save(entry);

            log.info("Updated knowledge entry {} for tenant {}", entryId, tenantId);

            return Result.success(entry);
        } catch (Exception e) {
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
        return knowledgeRepository.findAll().stream()
                .filter(entry -> entry.getTenantId().value().equals(tenantId.value()))
                .filter(KnowledgeEntry::isActive)
                .toList();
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
        int index = 0;

        log.info("Starting bulk import of {} entries for tenant {}",
                request.entries().size(), tenantId);

        for (CreateKnowledgeEntryRequest entryRequest : request.entries()) {
            try {
                Result<KnowledgeEntry> result = createKnowledgeEntry(tenantId, entryRequest);

                if (result.isSuccess()) {
                    successCount++;
                } else {
                    errors.add(new BulkImportResponse.ImportError(
                            index,
                            entryRequest.question(),
                            result.getError().orElse("Unknown error")
                    ));
                }
            } catch (Exception e) {
                errors.add(new BulkImportResponse.ImportError(
                        index,
                        entryRequest.question(),
                        e.getMessage()
                ));
            }

            index++;
        }

        int totalRequested = request.entries().size();
        int failureCount = totalRequested - successCount;

        log.info("Bulk import completed for tenant {}: {} succeeded, {} failed",
                tenantId, successCount, failureCount);

        return new BulkImportResponse(totalRequested, successCount, failureCount, errors);
    }
}
