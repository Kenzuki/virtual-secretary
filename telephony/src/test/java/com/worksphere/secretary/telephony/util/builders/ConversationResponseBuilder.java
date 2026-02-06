package com.worksphere.secretary.telephony.util.builders;

import com.worksphere.secretary.conversation.application.dto.ConversationResponse;
import com.worksphere.secretary.conversation.domain.model.ConversationAction;
import com.worksphere.secretary.conversation.domain.model.ConversationState;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Fluent builder for creating ConversationResponse instances in tests.
 * <p>
 * Stage 10.2 - Phase 1: Test Utilities
 * <p>
 * Reduces boilerplate in scenario tests by providing:
 * - Sensible defaults for all fields
 * - Fluent API for customization
 * - Pre-configured factory methods for common scenarios
 * <p>
 * Example usage:
 * <pre>{@code
 * ConversationResponse response = ConversationResponseBuilder.create()
 *     .withConversationId(conversationId)
 *     .withText("How can I help you?")
 *     .forFAQ()
 *     .build();
 * }</pre>
 */
public class ConversationResponseBuilder {
    private UUID conversationId;
    private String responseText = "Default response";
    private ConversationAction action = ConversationAction.PROVIDE_INFORMATION;
    private ConversationState currentState = ConversationState.INFO_QUERY;
    private boolean requiresClarification = false;
    private Map<String, String> accumulatedSlots = new HashMap<>();
    private double completionPercentage = 0.0;

    private ConversationResponseBuilder() {
    }

    /**
     * Creates a new builder with default values.
     */
    public static ConversationResponseBuilder create() {
        return new ConversationResponseBuilder();
    }

    /**
     * Sets the conversation ID.
     */
    public ConversationResponseBuilder withConversationId(UUID conversationId) {
        this.conversationId = conversationId;
        return this;
    }

    /**
     * Sets the response text.
     */
    public ConversationResponseBuilder withText(String text) {
        this.responseText = text;
        return this;
    }

    /**
     * Sets the conversation action.
     */
    public ConversationResponseBuilder withAction(ConversationAction action) {
        this.action = action;
        return this;
    }

    /**
     * Sets the conversation state.
     */
    public ConversationResponseBuilder withState(ConversationState state) {
        this.currentState = state;
        return this;
    }

    /**
     * Sets whether clarification is required.
     */
    public ConversationResponseBuilder withClarification(boolean requiresClarification) {
        this.requiresClarification = requiresClarification;
        return this;
    }

    /**
     * Sets the accumulated slots.
     */
    public ConversationResponseBuilder withSlots(Map<String, String> slots) {
        this.accumulatedSlots = new HashMap<>(slots);
        return this;
    }

    /**
     * Adds a single slot to accumulated slots.
     */
    public ConversationResponseBuilder withSlot(String key, String value) {
        this.accumulatedSlots.put(key, value);
        return this;
    }

    /**
     * Sets the completion percentage (0.0 to 1.0).
     */
    public ConversationResponseBuilder withCompletionPercentage(double percentage) {
        this.completionPercentage = percentage;
        return this;
    }

    /**
     * Adds metadata to accumulated slots.
     */
    public ConversationResponseBuilder withMetadata(String key, String value) {
        this.accumulatedSlots.put(key, value);
        return this;
    }

    /**
     * Adds multiple metadata entries.
     */
    public ConversationResponseBuilder withMetadata(Map<String, String> metadata) {
        this.accumulatedSlots.putAll(metadata);
        return this;
    }

    /**
     * Pre-configures builder for FAQ scenario.
     * - State: INFO_QUERY
     * - Action: PROVIDE_INFORMATION
     */
    public ConversationResponseBuilder forFAQ() {
        this.currentState = ConversationState.INFO_QUERY;
        this.action = ConversationAction.PROVIDE_INFORMATION;
        this.requiresClarification = false;
        return this;
    }

    /**
     * Pre-configures builder for booking scenario.
     * - State: SLOT_FILLING
     * - Action: CONTINUE_SLOT_FILLING
     */
    public ConversationResponseBuilder forBooking() {
        this.currentState = ConversationState.SLOT_FILLING;
        this.action = ConversationAction.CONTINUE_SLOT_FILLING;
        this.requiresClarification = false;
        return this;
    }

    /**
     * Pre-configures builder for escalation scenario.
     * - State: ESCALATION
     * - Action: ESCALATE
     */
    public ConversationResponseBuilder forEscalation() {
        this.currentState = ConversationState.ESCALATION;
        this.action = ConversationAction.ESCALATE;
        this.requiresClarification = false;
        return this;
    }

    /**
     * Pre-configures builder for confirmation scenario.
     * - State: CONFIRMATION
     * - Action: PROCEED_TO_CONFIRMATION
     */
    public ConversationResponseBuilder forConfirmation() {
        this.currentState = ConversationState.CONFIRMATION;
        this.action = ConversationAction.PROCEED_TO_CONFIRMATION;
        this.requiresClarification = false;
        return this;
    }

    /**
     * Pre-configures builder for goodbye scenario.
     * - State: GOODBYE
     * - Action: END_CONVERSATION
     */
    public ConversationResponseBuilder forGoodbye() {
        this.currentState = ConversationState.GOODBYE;
        this.action = ConversationAction.END_CONVERSATION;
        this.requiresClarification = false;
        return this;
    }

    /**
     * Pre-configures builder for clarification request.
     * - Action: REQUEST_CLARIFICATION
     * - requiresClarification: true
     */
    public ConversationResponseBuilder forClarification() {
        this.action = ConversationAction.REQUEST_CLARIFICATION;
        this.requiresClarification = true;
        return this;
    }

    /**
     * Builds the ConversationResponse instance.
     *
     * @throws IllegalStateException if conversationId is null
     */
    public ConversationResponse build() {
        if (conversationId == null) {
            throw new IllegalStateException("conversationId must be set");
        }
        return ConversationResponse.of(
                conversationId,
                responseText,
                action,
                currentState,
                requiresClarification,
                accumulatedSlots,
                completionPercentage
        );
    }
}
