package com.worksphere.secretary.telephony.domain.model;

/**
 * Enum representing the status of a phone call.
 */
public enum CallStatus {
    /**
     * Call has been initiated but not yet answered.
     */
    INITIATED,

    /**
     * Call is currently in progress (answered).
     */
    IN_PROGRESS,

    /**
     * Call has been completed successfully.
     */
    COMPLETED,

    /**
     * Call failed due to an error.
     */
    FAILED,

    /**
     * Call was not answered.
     */
    NO_ANSWER;

    /**
     * Checks if this status represents a terminal state.
     *
     * @return true if the call is in a terminal state
     */
    public boolean isTerminal() {
        return this == COMPLETED || this == FAILED || this == NO_ANSWER;
    }

    /**
     * Checks if this status represents an active call.
     *
     * @return true if the call is active
     */
    public boolean isActive() {
        return this == INITIATED || this == IN_PROGRESS;
    }
}
