package com.worksphere.secretary.conversation.infrastructure.nlu.claude.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Enhanced DTO for Claude NLU responses with support for both old and new field names.
 * <p>
 * This record provides backward compatibility by accepting both:
 * <ul>
 *   <li>Old format: extracted_slots, suggested_response</li>
 *   <li>New format: slots, reply_text, action, needs_clarification</li>
 * </ul>
 * <p>
 * Helper methods provide unified access regardless of which format was used.
 *
 * @param intent the detected intent type
 * @param slots extracted slot values (new format)
 * @param extractedSlots extracted slot values (legacy format)
 * @param confidence confidence score (0.0 to 1.0)
 * @param replyText suggested response text (new format)
 * @param suggestedResponse suggested response text (legacy format)
 * @param action suggested action to take (new format, optional)
 * @param needsClarification list of slots that need clarification (new format, optional)
 */
public record EnhancedClaudeNLUResponse(
    @JsonProperty("intent") String intent,

    // Support both old and new field names for slots
    @JsonProperty("slots") Map<String, String> slots,
    @JsonProperty("extracted_slots") Map<String, String> extractedSlots,

    @JsonProperty("confidence") double confidence,

    // Support both old and new field names for reply text
    @JsonProperty("reply_text") String replyText,
    @JsonProperty("suggested_response") String suggestedResponse,

    // New fields (optional)
    @JsonProperty("action") String action,
    @JsonProperty("needs_clarification") List<String> needsClarification
) {
    /**
     * Gets slots regardless of which field name was used.
     * Prefers the new "slots" field, falls back to "extracted_slots".
     *
     * @return map of slot names to values, never null
     */
    public Map<String, String> getSlots() {
        if (slots != null && !slots.isEmpty()) {
            return slots;
        }
        if (extractedSlots != null) {
            return extractedSlots;
        }
        return Collections.emptyMap();
    }

    /**
     * Gets reply text regardless of which field name was used.
     * Prefers the new "reply_text" field, falls back to "suggested_response".
     *
     * @return reply text, may be null if neither field was present
     */
    public String getReplyText() {
        if (replyText != null && !replyText.isBlank()) {
            return replyText;
        }
        return suggestedResponse;
    }

    /**
     * Gets the action with a safe default.
     *
     * @return action string, or "none" if not specified
     */
    public String getActionOrDefault() {
        return action != null && !action.isBlank() ? action : "none";
    }

    /**
     * Gets the clarifications list with a safe default.
     *
     * @return list of slots needing clarification, never null
     */
    public List<String> getClarificationsOrEmpty() {
        return needsClarification != null ? needsClarification : Collections.emptyList();
    }
}
