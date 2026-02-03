package com.worksphere.secretary.conversation.application.dto;

import com.worksphere.secretary.conversation.domain.model.ConversationAction;
import com.worksphere.secretary.conversation.domain.model.ConversationState;

import java.util.Map;
import java.util.UUID;

/**
 * DTO representing the response after processing a user utterance.
 * <p>
 * Contains the conversation state, the assistant's response text,
 * the action taken, and current slot status.
 *
 * @param conversationId       The conversation identifier
 * @param responseText         The text response to present to the user
 * @param action               The action that was taken or should be taken next
 * @param currentState         The current conversation state
 * @param requiresClarification Whether the response requires user clarification
 * @param accumulatedSlots     The current accumulated slots
 * @param completionPercentage The slot-filling completion percentage (0.0 to 1.0)
 */
public record ConversationResponse(
    UUID conversationId,
    String responseText,
    ConversationAction action,
    ConversationState currentState,
    boolean requiresClarification,
    Map<String, String> accumulatedSlots,
    double completionPercentage
) {
    /**
     * Creates a conversation response.
     *
     * @param conversationId       the conversation ID
     * @param responseText         the response text
     * @param action               the action taken
     * @param currentState         the current state
     * @param requiresClarification whether clarification is needed
     * @param accumulatedSlots     the accumulated slots
     * @param completionPercentage the completion percentage
     * @return a new ConversationResponse
     */
    public static ConversationResponse of(
        UUID conversationId,
        String responseText,
        ConversationAction action,
        ConversationState currentState,
        boolean requiresClarification,
        Map<String, String> accumulatedSlots,
        double completionPercentage
    ) {
        return new ConversationResponse(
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
