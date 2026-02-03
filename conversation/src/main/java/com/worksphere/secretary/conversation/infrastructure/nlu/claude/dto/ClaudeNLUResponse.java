package com.worksphere.secretary.conversation.infrastructure.nlu.claude.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Map;

public record ClaudeNLUResponse(
    @JsonProperty("intent") String intent,
    @JsonProperty("extracted_slots") Map<String, String> extractedSlots,
    @JsonProperty("confidence") double confidence,
    @JsonProperty("suggested_response") String suggestedResponse
) {}
