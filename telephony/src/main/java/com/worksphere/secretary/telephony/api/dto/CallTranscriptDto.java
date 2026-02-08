package com.worksphere.secretary.telephony.api.dto;

import java.util.List;

/**
 * DTO containing full conversation transcript for a call.
 */
public record CallTranscriptDto(
    List<ConversationTurnDto> turns,  // Structured conversation turns
    String rawTranscript,             // Raw transcript from STT (nullable)
    Double confidence                 // Average transcript confidence (nullable)
) {}
