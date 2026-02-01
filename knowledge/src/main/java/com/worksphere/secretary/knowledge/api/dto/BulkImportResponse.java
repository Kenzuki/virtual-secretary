package com.worksphere.secretary.knowledge.api.dto;

import java.util.List;

/**
 * Response DTO for bulk import operation.
 */
public record BulkImportResponse(
        int totalRequested,
        int successCount,
        int failureCount,
        List<ImportError> errors
) {
    public record ImportError(
            int index,
            String question,
            String errorMessage
    ) {
    }
}
