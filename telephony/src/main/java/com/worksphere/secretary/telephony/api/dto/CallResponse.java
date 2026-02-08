package com.worksphere.secretary.telephony.api.dto;

import java.util.UUID;

/**
 * Response DTO for single call with complete details.
 */
public record CallResponse(
    UUID id,
    UUID tenantId,
    String twilioCallSid,
    String callerId,
    String recipientNumber,
    String direction,
    String status,
    UUID conversationId,
    String recordingUrl,
    Integer recordingDuration,
    Integer duration,
    String startedAt,      // ISO-8601 format
    String answeredAt,     // ISO-8601 format
    String endedAt,        // ISO-8601 format
    String createdAt,      // ISO-8601 format
    CallTranscriptDto transcript  // null if no conversation
) {}
