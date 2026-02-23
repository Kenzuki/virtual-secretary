package com.worksphere.secretary.conversation.domain.model;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Represents the state of a conversation in the state machine.
 * <p>
 * State transitions:
 * <ul>
 *   <li>{@code GREETING} → {@code INFO_QUERY}, {@code SLOT_FILLING}, {@code ESCALATION}, {@code GOODBYE}</li>
 *   <li>{@code INFO_QUERY} → {@code INFO_QUERY} (follow-up query), {@code SLOT_FILLING}, {@code ESCALATION}, {@code GOODBYE}</li>
 *   <li>{@code SLOT_FILLING} → {@code SLOT_FILLING} (more slots needed), {@code CONFIRMATION}, {@code ESCALATION}, {@code GOODBYE}</li>
 *   <li>{@code CONFIRMATION} → {@code SLOT_FILLING} (user corrects data), {@code ESCALATION}, {@code GOODBYE}</li>
 *   <li>{@code ESCALATION} → {@code GOODBYE}</li>
 *   <li>{@code GOODBYE} — terminal state, no further transitions allowed</li>
 * </ul>
 */
public enum ConversationState {
    /**
     * Initial state - greeting the caller
     */
    GREETING(true, false),

    /**
     * Answering informational queries (FAQ mode)
     */
    INFO_QUERY(true, false),

    /**
     * Collecting data for booking/reservation
     */
    SLOT_FILLING(true, false),

    /**
     * Confirming collected data before processing
     */
    CONFIRMATION(true, false),

    /**
     * Escalated to human operator
     */
    ESCALATION(true, false),

    /**
     * Terminal state - conversation ended
     */
    GOODBYE(false, true);

    private static final Map<ConversationState, Set<ConversationState>> ALLOWED_TRANSITIONS = Map.of(
        GREETING, EnumSet.of(INFO_QUERY, SLOT_FILLING, ESCALATION, GOODBYE),
        INFO_QUERY, EnumSet.of(INFO_QUERY, SLOT_FILLING, ESCALATION, GOODBYE),
        SLOT_FILLING, EnumSet.of(SLOT_FILLING, CONFIRMATION, ESCALATION, GOODBYE),
        CONFIRMATION, EnumSet.of(SLOT_FILLING, GOODBYE, ESCALATION),
        ESCALATION, EnumSet.of(GOODBYE),
        GOODBYE, EnumSet.noneOf(ConversationState.class)
    );

    private final boolean requiresUserInput;
    private final boolean terminal;

    ConversationState(boolean requiresUserInput, boolean terminal) {
        this.requiresUserInput = requiresUserInput;
        this.terminal = terminal;
    }

    /**
     * Checks if transition to the target state is allowed.
     *
     * @param targetState the state to transition to
     * @return true if transition is allowed, false otherwise
     */
    public boolean canTransitionTo(ConversationState targetState) {
        return ALLOWED_TRANSITIONS.get(this).contains(targetState);
    }

    /**
     * Gets all allowed transitions from this state.
     *
     * @return set of states that can be transitioned to from this state
     */
    public Set<ConversationState> getAllowedTransitions() {
        return EnumSet.copyOf(ALLOWED_TRANSITIONS.get(this));
    }

    /**
     * Checks if this is a terminal state (no further transitions allowed).
     *
     * @return true if terminal state, false otherwise
     */
    public boolean isTerminal() {
        return terminal;
    }

    /**
     * Checks if this state requires user input to proceed.
     *
     * @return true if user input is required, false otherwise
     */
    public boolean requiresUserInput() {
        return requiresUserInput;
    }
}
