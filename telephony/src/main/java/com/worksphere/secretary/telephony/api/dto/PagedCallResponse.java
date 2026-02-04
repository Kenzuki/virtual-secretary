package com.worksphere.secretary.telephony.api.dto;

import java.util.List;

/**
 * Paginated response wrapper for call lists.
 */
public record PagedCallResponse(
    List<CallListItemResponse> calls,
    int page,
    int size,
    long totalElements,
    int totalPages,
    boolean hasNext,
    boolean hasPrevious
) {}
