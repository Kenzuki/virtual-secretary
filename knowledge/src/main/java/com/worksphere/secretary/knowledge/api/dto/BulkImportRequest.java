package com.worksphere.secretary.knowledge.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/**
 * Request DTO for bulk importing knowledge entries.
 */
public record BulkImportRequest(
        @NotEmpty(message = "Entries list cannot be empty")
        @Valid
        List<CreateKnowledgeEntryRequest> entries
) {
}
