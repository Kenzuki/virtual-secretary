package com.worksphere.secretary.conversation.domain.service;

import com.worksphere.secretary.conversation.domain.action.ActionContext;
import com.worksphere.secretary.conversation.domain.action.ActionExecutor;
import com.worksphere.secretary.conversation.domain.action.ActionResult;
import com.worksphere.secretary.conversation.domain.model.Conversation;
import com.worksphere.secretary.conversation.domain.model.ConversationAction;
import com.worksphere.secretary.conversation.domain.model.Intent;
import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Objects;

/**
 * Domain service that bridges ConversationOrchestrator and ActionExecutor.
 * <p>
 * This service is responsible for:
 * - Mapping ConversationAction enum values to action names
 * - Determining when actions should be executed
 * - Constructing ActionContext from conversation state
 * - Executing actions via ActionExecutor
 * - Translating ActionResult to domain-friendly ActionExecutionResult
 * - Handling errors gracefully
 * <p>
 * The service implements the translation layer between orchestration decisions
 * (what should happen) and action execution (making it happen).
 */
public class ActionOrchestrationService {
    private static final Logger logger = LoggerFactory.getLogger(ActionOrchestrationService.class);

    private final ActionExecutor actionExecutor;

    /**
     * Creates a new ActionOrchestrationService.
     *
     * @param actionExecutor the action executor for running actions
     */
    public ActionOrchestrationService(ActionExecutor actionExecutor) {
        this.actionExecutor = Objects.requireNonNull(actionExecutor, "ActionExecutor cannot be null");
    }

    /**
     * Determines if a conversation action requires actual action execution.
     * <p>
     * Some conversation actions (like CONTINUE_SLOT_FILLING or REQUEST_CLARIFICATION)
     * don't require executing registered actions - they only affect conversation flow.
     * Others (like EXECUTE_BOOKING) require executing actual business logic actions.
     *
     * @param action the conversation action to check
     * @return true if the action requires execution, false otherwise
     */
    public boolean requiresActionExecution(ConversationAction action) {
        if (action == null) {
            return false;
        }

        return switch (action) {
            case EXECUTE_BOOKING, EXECUTE_RESCHEDULE, EXECUTE_CANCEL,
                 PROVIDE_INFORMATION, ESCALATE -> true;
            case CONTINUE_SLOT_FILLING, REQUEST_CLARIFICATION,
                 PROCEED_TO_CONFIRMATION, END_CONVERSATION, WAIT -> false;
        };
    }

    /**
     * Executes an action if it requires execution, based on the conversation action.
     * <p>
     * This method:
     * 1. Checks if the conversation action requires execution
     * 2. Maps the conversation action to the appropriate action name
     * 3. Builds the action context from conversation state
     * 4. Executes the action via ActionExecutor
     * 5. Translates the result to ActionExecutionResult
     *
     * @param conversationAction the conversation action from orchestration
     * @param conversation the current conversation state
     * @param tenantId the tenant identifier
     * @return Result containing ActionExecutionResult, or error if execution fails
     */
    public Result<ActionExecutionResult> executeActionIfNeeded(
        ConversationAction conversationAction,
        Conversation conversation,
        TenantId tenantId
    ) {
        Objects.requireNonNull(conversationAction, "ConversationAction cannot be null");
        Objects.requireNonNull(conversation, "Conversation cannot be null");
        Objects.requireNonNull(tenantId, "TenantId cannot be null");

        // Check if action requires execution
        if (!requiresActionExecution(conversationAction)) {
            logger.debug("Action {} does not require execution, skipping", conversationAction);
            return Result.success(ActionExecutionResult.skipped(conversationAction));
        }

        // Map conversation action to action name
        String actionName = mapConversationActionToActionName(conversationAction);
        if (actionName == null) {
            logger.warn("No action mapping found for conversation action: {}", conversationAction);
            return Result.failure("No action mapping for: " + conversationAction);
        }

        // Build action context
        Intent intent = conversation.getCurrentIntent();
        if (intent == null) {
            logger.warn("Cannot execute action without intent for conversation {}", conversation.getId());
            return Result.failure("No intent available for action execution");
        }

        ActionContext context = new ActionContext(
            tenantId,
            conversation,
            intent,
            conversation.getAccumulatedSlots()
        );

        // Execute the action
        logger.info("Executing action '{}' for conversation action {} in conversation {}",
            actionName, conversationAction, conversation.getId());

        try {
            ActionResult<?> actionResult = actionExecutor.execute(actionName, context);

            if (actionResult.isSuccess()) {
                logger.info("Action '{}' executed successfully", actionName);
                return Result.success(
                    ActionExecutionResult.success(conversationAction, actionName, actionResult)
                );
            } else {
                String errorMessage = actionResult.getErrorMessage()
                    .orElse("Action execution failed without error message");
                logger.warn("Action '{}' failed: {}", actionName, errorMessage);
                return Result.success(
                    ActionExecutionResult.failure(conversationAction, actionName, errorMessage, actionResult)
                );
            }
        } catch (Exception e) {
            logger.error("Exception during action execution for '{}': {}", actionName, e.getMessage(), e);
            return Result.failure("Action execution error: " + e.getMessage());
        }
    }

    /**
     * Maps a ConversationAction enum value to the corresponding action name.
     * <p>
     * This mapping connects orchestration decisions to registered actions:
     * - EXECUTE_BOOKING → "CREATE_BOOKING"
     * - EXECUTE_RESCHEDULE → "RESCHEDULE_BOOKING"
     * - EXECUTE_CANCEL → "CANCEL_BOOKING"
     * - PROVIDE_INFORMATION → "LOOKUP_FAQ"
     * - ESCALATE → "TRANSFER_HUMAN"
     *
     * @param action the conversation action
     * @return the action name, or null if no mapping exists
     */
    private String mapConversationActionToActionName(ConversationAction action) {
        return switch (action) {
            case EXECUTE_BOOKING -> "CREATE_BOOKING";
            case EXECUTE_RESCHEDULE -> "RESCHEDULE_BOOKING";
            case EXECUTE_CANCEL -> "CANCEL_BOOKING";
            case PROVIDE_INFORMATION -> "LOOKUP_FAQ";
            case ESCALATE -> "TRANSFER_HUMAN";
            default -> null;
        };
    }
}
