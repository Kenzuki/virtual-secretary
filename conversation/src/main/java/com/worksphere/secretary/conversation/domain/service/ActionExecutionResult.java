package com.worksphere.secretary.conversation.domain.service;

import com.worksphere.secretary.conversation.domain.action.ActionResult;
import com.worksphere.secretary.conversation.domain.model.ConversationAction;

/**
 * Domain model wrapping action execution results with orchestration context.
 * <p>
 * This record bridges the gap between the ActionExecutor's ActionResult and
 * the domain orchestration layer, providing context about which conversation
 * action triggered the execution and whether it was actually executed.
 * <p>
 * Factory methods provide clear semantics for different execution outcomes:
 * - skipped: Action was not executed (doesn't require execution)
 * - success: Action executed successfully
 * - failure: Action execution failed
 */
public record ActionExecutionResult(
    ConversationAction conversationAction,
    String actionName,
    boolean executed,
    boolean succeeded,
    String errorMessage,
    ActionResult<?> actionResult
) {
    /**
     * Creates a result for an action that was skipped (not executed).
     * <p>
     * Used for conversation actions that don't require actual execution,
     * such as CONTINUE_SLOT_FILLING or REQUEST_CLARIFICATION.
     *
     * @param conversationAction the conversation action that was skipped
     * @return an ActionExecutionResult indicating the action was not executed
     */
    public static ActionExecutionResult skipped(ConversationAction conversationAction) {
        return new ActionExecutionResult(
            conversationAction,
            null,
            false,
            false,
            null,
            null
        );
    }

    /**
     * Creates a result for a successfully executed action.
     *
     * @param conversationAction the conversation action that triggered the execution
     * @param actionName the name of the executed action
     * @param actionResult the result from the action executor
     * @return an ActionExecutionResult indicating successful execution
     */
    public static ActionExecutionResult success(
        ConversationAction conversationAction,
        String actionName,
        ActionResult<?> actionResult
    ) {
        return new ActionExecutionResult(
            conversationAction,
            actionName,
            true,
            true,
            null,
            actionResult
        );
    }

    /**
     * Creates a result for a failed action execution.
     *
     * @param conversationAction the conversation action that triggered the execution
     * @param actionName the name of the action that failed
     * @param errorMessage the error message describing the failure
     * @param actionResult the result from the action executor (may contain additional context)
     * @return an ActionExecutionResult indicating failed execution
     */
    public static ActionExecutionResult failure(
        ConversationAction conversationAction,
        String actionName,
        String errorMessage,
        ActionResult<?> actionResult
    ) {
        return new ActionExecutionResult(
            conversationAction,
            actionName,
            true,
            false,
            errorMessage,
            actionResult
        );
    }

    /**
     * Checks if the action was executed.
     *
     * @return true if the action was executed, false if skipped
     */
    public boolean wasExecuted() {
        return executed;
    }

    /**
     * Checks if the action execution was successful.
     * <p>
     * Note: Returns false for both skipped and failed executions.
     *
     * @return true if executed successfully, false otherwise
     */
    public boolean wasSuccessful() {
        return executed && succeeded;
    }

    /**
     * Checks if the action execution failed.
     * <p>
     * Note: Returns false for skipped actions.
     *
     * @return true if executed but failed, false otherwise
     */
    public boolean hasFailed() {
        return executed && !succeeded;
    }
}
