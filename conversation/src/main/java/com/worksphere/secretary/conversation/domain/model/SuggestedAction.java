package com.worksphere.secretary.conversation.domain.model;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Enumeration of suggested actions returned by the LLM.
 * <p>
 * These are business-level action suggestions that the LLM can recommend.
 * The orchestrator maps these suggestions to {@link ConversationAction} for execution.
 * <p>
 * This enum represents the LLM's understanding of what action should be taken,
 * which may differ from the internal orchestration actions.
 */
public enum SuggestedAction {
    /**
     * No specific action suggested
     */
    NONE,

    /**
     * Check availability for the requested service/time
     */
    CHECK_AVAILABILITY,

    /**
     * Create a new booking
     */
    CREATE_BOOKING,

    /**
     * Update an existing booking
     */
    UPDATE_BOOKING,

    /**
     * Cancel an existing booking
     */
    CANCEL_BOOKING,

    /**
     * Look up frequently asked questions
     */
    LOOKUP_FAQ,

    /**
     * Transfer to human agent
     */
    TRANSFER_HUMAN;

    private static final Logger logger = LoggerFactory.getLogger(SuggestedAction.class);

    /**
     * Converts a string value to SuggestedAction.
     * <p>
     * Handles various formats:
     * <ul>
     *   <li>Uppercase with underscores: "CREATE_BOOKING"</li>
     *   <li>Lowercase with hyphens: "create-booking"</li>
     *   <li>Lowercase with underscores: "create_booking"</li>
     *   <li>Mixed case variations</li>
     * </ul>
     * <p>
     * If the value cannot be parsed, returns {@link #NONE} as a safe default.
     *
     * @param action the string representation of the action
     * @return the corresponding SuggestedAction, or NONE if invalid
     */
    public static SuggestedAction fromString(String action) {
        if (action == null || action.isBlank()) {
            return NONE;
        }

        try {
            // Normalize: trim, uppercase and replace hyphens with underscores
            String normalized = action.trim().toUpperCase().replace('-', '_');
            return valueOf(normalized);
        } catch (IllegalArgumentException e) {
            logger.warn("Unknown action '{}', defaulting to NONE", action);
            return NONE;
        }
    }
}
