package com.worksphere.secretary.conversation.domain.action.impl;

import com.worksphere.secretary.conversation.domain.action.Action;
import com.worksphere.secretary.conversation.domain.action.ActionContext;
import com.worksphere.secretary.conversation.domain.action.ActionResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;

/**
 * Action for transferring the call to a human agent.
 * <p>
 * This action is triggered when:
 * - The AI cannot handle the request
 * - Confidence is very low
 * - The user explicitly requests human assistance
 * <p>
 * The action marks the conversation for escalation but doesn't perform
 * the actual transfer - that's handled by the telephony module.
 */
public class TransferHumanAction implements Action<Void> {

    private static final Logger logger = LoggerFactory.getLogger(TransferHumanAction.class);
    private static final String ACTION_NAME = "TRANSFER_HUMAN";

    @Override
    public String getName() {
        return ACTION_NAME;
    }

    @Override
    public ActionResult<Void> execute(ActionContext context) {
        logger.info("Executing transfer to human for tenant: {}, conversation: {}",
            context.tenantId(),
            context.conversation().getId());

        try {
            // Create metadata to provide context for the human agent
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("tenantId", context.tenantId().value());
            metadata.put("conversationId", context.conversation().getId());
            metadata.put("intent", context.intent().getType().name());
            metadata.put("reason", "User requested human assistance or AI confidence too low");

            // Include collected slots for context
            if (!context.slots().isEmpty()) {
                metadata.put("collectedSlots", context.getAllSlots());
            }

            logger.info("Transfer to human prepared for conversation: {}", context.conversation().getId());
            return ActionResult.success(null, metadata);

        } catch (Exception e) {
            logger.error("Failed to prepare transfer to human: {}", e.getMessage(), e);
            return ActionResult.failure("Failed to transfer to human: " + e.getMessage());
        }
    }

    @Override
    public boolean canExecute(ActionContext context) {
        // Transfer to human can always be executed
        return true;
    }

    @Override
    public String getDescription() {
        return "Transfers the conversation to a human agent";
    }
}
