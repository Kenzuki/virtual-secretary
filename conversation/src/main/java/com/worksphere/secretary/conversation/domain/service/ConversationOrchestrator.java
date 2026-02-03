package com.worksphere.secretary.conversation.domain.service;

import com.worksphere.secretary.conversation.domain.model.Conversation;
import com.worksphere.secretary.conversation.domain.model.ConversationAction;
import com.worksphere.secretary.conversation.domain.service.nlu.NLUResult;
import com.worksphere.secretary.domain.core.Result;

/**
 * Domain service interface for orchestrating conversation flow.
 * <p>
 * The orchestrator is the main decision-making component that:
 * - Processes user utterances through the conversation flow
 * - Determines next actions based on intent, confidence, and slots
 * - Generates clarification prompts when needed
 * - Decides when to escalate vs continue vs request clarification
 * <p>
 * This is the core of the conversation management logic.
 */
public interface ConversationOrchestrator {

    /**
     * Processes a user utterance and determines the next action.
     * <p>
     * This is the main entry point for conversation orchestration.
     * It analyzes the NLU result, current conversation state, and
     * determines the appropriate action and response.
     *
     * @param conversation the current conversation
     * @param transcript   the user's utterance (transcript)
     * @param nluResult    the result of NLU analysis
     * @return a Result containing the OrchestrationResult or an error
     */
    Result<OrchestrationResult> processUtterance(
        Conversation conversation,
        String transcript,
        NLUResult nluResult
    );

    /**
     * Determines the next action based on conversation state and context.
     * <p>
     * This method encapsulates the decision logic for what action
     * to take next in the conversation flow.
     *
     * @param conversation the current conversation
     * @return the next action to execute
     */
    ConversationAction determineNextAction(Conversation conversation);

    /**
     * Checks if the conversation is ready to execute the intent action.
     * <p>
     * Verifies that all required slots are filled and validated.
     *
     * @param conversation the current conversation
     * @return true if ready to execute, false if more slot-filling needed
     */
    boolean isReadyToExecute(Conversation conversation);
}
