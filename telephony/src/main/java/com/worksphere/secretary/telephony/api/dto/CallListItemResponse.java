package com.worksphere.secretary.telephony.api.dto;

import java.util.UUID;

/**
 * Lightweight DTO for call list view with essential information only.
 */
public record CallListItemResponse(
    UUID id,
    String callerId,
    String direction,
    String status,
    Integer duration,
    boolean hasRecording,
    String startedAt,
    String createdAt
) {}
