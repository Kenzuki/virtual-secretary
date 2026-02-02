package com.worksphere.secretary.conversation.domain.model;

/**
 * Enumeration of conversation intent types.
 * Based on the LLM prompt template from high-level-architecture.md.
 */
public enum IntentType {
    /**
     * User greeting or opening conversation
     */
    GREETING,

    /**
     * User requesting information (hours, services, pricing)
     */
    INFO_QUERY,

    /**
     * User wants to book a new appointment
     */
    BOOK_APPOINTMENT,

    /**
     * User wants to reschedule existing appointment
     */
    RESCHEDULE,

    /**
     * User wants to cancel appointment
     */
    CANCEL,

    /**
     * User requests human agent escalation
     */
    ESCALATE,

    /**
     * User ending conversation
     */
    GOODBYE,

    /**
     * System needs clarification from user
     */
    CLARIFICATION,

    /**
     * Intent could not be determined
     */
    UNKNOWN
}
