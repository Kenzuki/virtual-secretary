package com.worksphere.secretary.conversation.domain.model;

/**
 * Enumeration of possible actions in conversation orchestration.
 * <p>
 * These actions represent the decisions made by the orchestrator
 * to drive the conversation flow forward.
 */
public enum ConversationAction {
    /**
     * Continue slot-filling process - more information needed
     */
    CONTINUE_SLOT_FILLING,

    /**
     * Request clarification from user due to ambiguity or low confidence
     */
    REQUEST_CLARIFICATION,

    /**
     * All required slots collected, proceed to confirmation
     */
    PROCEED_TO_CONFIRMATION,

    /**
     * Execute booking action with collected data
     */
    EXECUTE_BOOKING,

    /**
     * Execute reschedule action with collected data
     */
    EXECUTE_RESCHEDULE,

    /**
     * Execute cancellation action with collected data
     */
    EXECUTE_CANCEL,

    /**
     * Provide information in response to user query (FAQ mode)
     */
    PROVIDE_INFORMATION,

    /**
     * Escalate to human agent due to low confidence or explicit request
     */
    ESCALATE,

    /**
     * End the conversation gracefully
     */
    END_CONVERSATION,

    /**
     * Wait for user input (conversation in progress, no action needed)
     */
    WAIT
}
