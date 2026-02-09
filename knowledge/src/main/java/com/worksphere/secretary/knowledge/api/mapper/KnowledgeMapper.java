package com.worksphere.secretary.knowledge.api.mapper;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.knowledge.api.dto.*;
import com.worksphere.secretary.knowledge.domain.KnowledgeCategory;
import com.worksphere.secretary.knowledge.domain.KnowledgeEntry;
import com.worksphere.secretary.knowledge.domain.KnowledgeSearchService.KnowledgeSearchResult;
import org.mapstruct.*;

/**
 * MapStruct mapper for converting between domain entities and DTOs.
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface KnowledgeMapper {

    // KnowledgeEntry mappings
    default KnowledgeEntryResponse toResponse(KnowledgeEntry entry) {
        if (entry == null) {
            return null;
        }

        return new KnowledgeEntryResponse(
            entry.getId() != null ? entry.getId().toString() : null,
            entry.getTenantId().value().toString(),
            entry.getQuestion(),
            entry.getAnswer(),
            entry.getCategory().value(),
            entry.isActive(),
            entry.hasEmbedding(),
            entry.getMetadata(),
            entry.getCreatedAt(),
            entry.getUpdatedAt()
        );
    }

    // KnowledgeSearchResult mappings
    default KnowledgeSearchResultResponse toSearchResultResponse(KnowledgeSearchResult result) {
        if (result == null) {
            return null;
        }

        String confidenceLevel;
        if (result.isHighConfidence()) {
            confidenceLevel = "HIGH";
        } else if (result.isMediumConfidence()) {
            confidenceLevel = "MEDIUM";
        } else {
            confidenceLevel = "LOW";
        }

        return new KnowledgeSearchResultResponse(
            toResponse(result.entry()),
            result.similarityScore(),
            confidenceLevel
        );
    }

    // Create KnowledgeEntry from request
    default KnowledgeEntry toEntity(CreateKnowledgeEntryRequest request, TenantId tenantId) {
        if (request == null) {
            return null;
        }

        KnowledgeCategory category = KnowledgeCategory.of(request.category());
        KnowledgeEntry entry = new KnowledgeEntry(
            tenantId,
            request.question(),
            request.answer(),
            category
        );

        if (request.metadata() != null && !request.metadata().isBlank()) {
            entry.setMetadata(request.metadata());
        }

        return entry;
    }

    // Update KnowledgeEntry from request
    default void updateEntityFromRequest(UpdateKnowledgeEntryRequest request, KnowledgeEntry entry) {
        if (request == null) {
            return;
        }

        if (request.question() != null && !request.question().isBlank()) {
            entry.updateQuestion(request.question());
        }

        if (request.answer() != null && !request.answer().isBlank()) {
            entry.updateAnswer(request.answer());
        }

        if (request.category() != null && !request.category().isBlank()) {
            entry.updateCategory(KnowledgeCategory.of(request.category()));
        }

        if (request.metadata() != null) {
            entry.setMetadata(request.metadata().isBlank() ? null : request.metadata());
        }
    }
}
