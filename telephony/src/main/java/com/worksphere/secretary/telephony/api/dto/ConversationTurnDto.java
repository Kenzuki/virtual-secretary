package com.worksphere.secretary.telephony.api.dto;

/**
 * DTO representing a single turn in a conversation.
 */
public record ConversationTurnDto(
    String role,              // "USER" or "ASSISTANT"
    String content,           // Turn text content
    String timestamp,         // ISO-8601 format
    Integer sequenceNumber    // Turn order in conversation
) {}
