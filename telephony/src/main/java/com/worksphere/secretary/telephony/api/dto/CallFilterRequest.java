package com.worksphere.secretary.telephony.api.dto;

/**
 * Request DTO for filtering and searching calls.
 * <p>
 * Spring will automatically bind query parameters to this record.
 * Example: GET /api/calls?status=COMPLETED&page=0&size=20
 */
public record CallFilterRequest(
    String status,           // Optional: filter by status
    String callerId,         // Optional: filter by caller
    String startDate,        // Optional: ISO-8601 date
    String endDate,          // Optional: ISO-8601 date
    Boolean hasRecording,    // Optional: true/false/null
    Integer page,            // Page number (0-indexed), default 0
    Integer size             // Page size, default 20
) {
    /**
     * Compact constructor with validation and defaults.
     */
    public CallFilterRequest {
        // Apply defaults if null
        if (page == null) page = 0;
        if (size == null) size = 20;

        // Validate
        if (page < 0) page = 0;
        if (size <= 0 || size > 100) size = 20;
    }
}
