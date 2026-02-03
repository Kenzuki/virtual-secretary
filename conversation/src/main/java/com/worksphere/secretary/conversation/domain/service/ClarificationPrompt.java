package com.worksphere.secretary.conversation.domain.service;

/**
 * Represents a clarification prompt to be presented to the user.
 * <p>
 * Used when the system needs additional information or clarification
 * due to missing slots, validation errors, or low confidence.
 *
 * @param question      The question to ask the user
 * @param reason        The reason for asking (e.g., "missing_slot", "validation_error", "low_confidence")
 * @param context       Additional context (e.g., slot name, invalid value)
 * @param suggestedNext The next expected action after clarification
 */
public record ClarificationPrompt(
    String question,
    String reason,
    String context,
    String suggestedNext
) {
    /**
     * Creates a clarification prompt for a missing slot.
     *
     * @param slotName     the name of the missing slot
     * @param promptText   the question to ask the user
     * @param suggestedNext the next expected action
     * @return a new ClarificationPrompt
     */
    public static ClarificationPrompt forMissingSlot(
        String slotName,
        String promptText,
        String suggestedNext
    ) {
        return new ClarificationPrompt(
            promptText,
            "missing_slot",
            slotName,
            suggestedNext
        );
    }

    /**
     * Creates a clarification prompt for an invalid slot value.
     *
     * @param slotName      the name of the slot with invalid value
     * @param invalidValue  the invalid value provided
     * @param promptText    the question to ask the user
     * @param suggestedNext the next expected action
     * @return a new ClarificationPrompt
     */
    public static ClarificationPrompt forInvalidSlot(
        String slotName,
        String invalidValue,
        String promptText,
        String suggestedNext
    ) {
        return new ClarificationPrompt(
            promptText,
            "validation_error",
            String.format("slot=%s, value=%s", slotName, invalidValue),
            suggestedNext
        );
    }

    /**
     * Creates a clarification prompt for low confidence intent recognition.
     *
     * @param promptText    the question to ask the user
     * @param suggestedNext the next expected action
     * @return a new ClarificationPrompt
     */
    public static ClarificationPrompt forLowConfidence(
        String promptText,
        String suggestedNext
    ) {
        return new ClarificationPrompt(
            promptText,
            "low_confidence",
            "intent_unclear",
            suggestedNext
        );
    }
}
