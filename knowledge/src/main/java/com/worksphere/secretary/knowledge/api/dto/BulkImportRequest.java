package com.worksphere.secretary.knowledge.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Request DTO for bulk importing knowledge entries.
 */
public record BulkImportRequest(
        @NotEmpty(message = "Entries list cannot be empty")
        @Size(max = 100, message = "Entries list must not exceed 100 items")
        @Valid
        List<CreateKnowledgeEntryRequest> entries
) {
}
