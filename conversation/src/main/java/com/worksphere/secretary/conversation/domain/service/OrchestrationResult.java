package com.worksphere.secretary.conversation.domain.service;

import com.worksphere.secretary.conversation.domain.model.ConversationAction;
import com.worksphere.secretary.conversation.domain.model.ConversationState;

/**
 * Result of conversation orchestration containing the action to take and response.
 * <p>
 * This is the output of the ConversationOrchestrator after processing a user utterance.
 *
 * @param responseText          The text response to present to the user
 * @param action                The action to execute next
 * @param suggestedState        The suggested next conversation state (may be null if no transition needed)
 * @param requiresClarification Whether this result requires user clarification
 * @param clarificationPrompt   The clarification prompt (if requiresClarification is true)
 */
public record OrchestrationResult(
    String responseText,
    ConversationAction action,
    ConversationState suggestedState,
    boolean requiresClarification,
    ClarificationPrompt clarificationPrompt
) {
    /**
     * Creates an orchestration result that requests clarification from the user.
     *
     * @param prompt the clarification prompt to present
     * @return a new OrchestrationResult with REQUEST_CLARIFICATION action
     */
    public static OrchestrationResult clarification(ClarificationPrompt prompt) {
        return new OrchestrationResult(
            prompt.question(),
            ConversationAction.REQUEST_CLARIFICATION,
            null, // no state transition for clarification
            true,
            prompt
        );
    }

    /**
     * Creates an orchestration result to proceed with the conversation.
     *
     * @param responseText   the text to present to the user
     * @param action         the action to execute
     * @param suggestedState the suggested next state (may be null)
     * @return a new OrchestrationResult
     */
    public static OrchestrationResult proceed(
        String responseText,
        ConversationAction action,
        ConversationState suggestedState
    ) {
        return new OrchestrationResult(
            responseText,
            action,
            suggestedState,
            false,
            null
        );
    }

    /**
     * Creates an orchestration result to escalate to a human agent.
     *
     * @param reason the reason for escalation
     * @return a new OrchestrationResult with ESCALATE action
     */
    public static OrchestrationResult escalate(String reason) {
        return new OrchestrationResult(
            "Let me connect you with one of our team members who can better assist you. " + reason,
            ConversationAction.ESCALATE,
            ConversationState.ESCALATION,
            false,
            null
        );
    }

    /**
     * Creates an orchestration result to end the conversation.
     *
     * @param farewell the farewell message
     * @return a new OrchestrationResult with END_CONVERSATION action
     */
    public static OrchestrationResult endConversation(String farewell) {
        return new OrchestrationResult(
            farewell,
            ConversationAction.END_CONVERSATION,
            ConversationState.GOODBYE,
            false,
            null
        );
    }
}
