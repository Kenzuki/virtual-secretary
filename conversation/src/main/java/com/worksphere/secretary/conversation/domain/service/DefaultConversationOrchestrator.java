package com.worksphere.secretary.conversation.domain.service;

import com.worksphere.secretary.conversation.config.ConversationMessageProperties;
import com.worksphere.secretary.conversation.config.ConversationProperties;
import com.worksphere.secretary.conversation.domain.model.*;
import com.worksphere.secretary.conversation.domain.service.nlu.NLUResult;
import com.worksphere.secretary.domain.core.Result;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Default implementation of ConversationOrchestrator.
 * <p>
 * Core orchestration logic:
 * 1. Check confidence level (below conversation.confidence.very-low-threshold = escalate,
 *    between very-low-threshold and conversation.confidence.low-threshold = clarify)
 * 2. Handle terminal intents (GOODBYE, ESCALATE)
 * 3. Handle informational intents (GREETING, INFO_QUERY)
 * 4. Manage slot-filling flow for booking-related intents
 * 5. Validate slots and generate clarifications as needed
 */
public class DefaultConversationOrchestrator implements ConversationOrchestrator {

    private final SlotFillingEngine slotFillingEngine;
    private final ClarificationStrategy clarificationStrategy;
    private final SlotValidator slotValidator;
    private final ConversationProperties properties;
    private final ConversationMessageProperties messages;

    public DefaultConversationOrchestrator(
        SlotFillingEngine slotFillingEngine,
        ClarificationStrategy clarificationStrategy,
        SlotValidator slotValidator,
        ConversationProperties properties,
        ConversationMessageProperties messages
    ) {
        this.slotFillingEngine = Objects.requireNonNull(slotFillingEngine, "SlotFillingEngine cannot be null");
        this.clarificationStrategy = Objects.requireNonNull(clarificationStrategy, "ClarificationStrategy cannot be null");
        this.slotValidator = Objects.requireNonNull(slotValidator, "SlotValidator cannot be null");
        this.properties = Objects.requireNonNull(properties, "ConversationProperties cannot be null");
        this.messages = Objects.requireNonNull(messages, "ConversationMessageProperties cannot be null");
    }

    @Override
    public Result<OrchestrationResult> processUtterance(
        Conversation conversation,
        String transcript,
        NLUResult nluResult
    ) {
        if (conversation == null || transcript == null || nluResult == null) {
            return Result.failure("Conversation, transcript, and NLU result cannot be null");
        }

        Intent intent = nluResult.intent();
        Confidence confidence = nluResult.confidence();
        Map<String, String> extractedSlots = nluResult.extractedSlots();
        SuggestedAction suggestedAction = nluResult.suggestedAction();
        List<String> needsClarification = nluResult.needsClarification();

        // Step 1: Consider LLM's suggested action
        if (suggestedAction == SuggestedAction.TRANSFER_HUMAN) {
            return Result.success(OrchestrationResult.escalate(
                nluResult.suggestedResponse() != null
                    ? nluResult.suggestedResponse()
                    : messages.escalationMessage()
            ));
        }

        // Step 2: Check confidence level
        if (confidence.asDouble() < properties.getVeryLowThreshold()) {
            return Result.success(OrchestrationResult.escalate(
                messages.veryLowConfidenceMessage()
            ));
        }

        if (confidence.asDouble() < properties.getLowThreshold()) {
            // If LLM provided specific slots needing clarification, use those
            if (!needsClarification.isEmpty()) {
                String firstSlot = needsClarification.getFirst();
                ClarificationPrompt prompt = clarificationStrategy.generateSlotClarification(
                    firstSlot,
                    intent,
                    conversation.getContext(properties.getRecentTurnsCount())
                );
                return Result.success(OrchestrationResult.clarification(prompt));
            }

            ClarificationPrompt prompt = clarificationStrategy.generateIntentClarification(
                List.of(intent),
                confidence
            );
            return Result.success(OrchestrationResult.clarification(prompt));
        }

        // Step 2: Handle terminal intents
        if (intent.getType() == IntentType.GOODBYE) {
            return Result.success(OrchestrationResult.endConversation(
                nluResult.suggestedResponse() != null
                    ? nluResult.suggestedResponse()
                    : messages.goodbyeFallbackMessage()
            ));
        }

        if (intent.getType() == IntentType.ESCALATE) {
            return Result.success(OrchestrationResult.escalate(
                messages.escalationMessage()
            ));
        }

        // Step 3: Handle informational intents (no slot-filling needed)
        if (intent.getType() == IntentType.GREETING) {
            return Result.success(OrchestrationResult.proceed(
                nluResult.suggestedResponse() != null
                    ? nluResult.suggestedResponse()
                    : messages.greetingFallbackMessage(),
                ConversationAction.WAIT,
                null // stay in current state
            ));
        }

        if (intent.getType() == IntentType.INFO_QUERY) {
            return Result.success(OrchestrationResult.proceed(
                nluResult.suggestedResponse() != null
                    ? nluResult.suggestedResponse()
                    : messages.infoQueryFallbackMessage(),
                ConversationAction.PROVIDE_INFORMATION,
                ConversationState.INFO_QUERY
            ));
        }

        // Step 4: Handle booking-related intents (slot-filling flow)
        if (intent.requiresSlotFilling()) {
            return handleSlotFillingFlow(conversation, intent, extractedSlots);
        }

        // Fallback for unknown intent
        ClarificationPrompt prompt = clarificationStrategy.generateIntentClarification(
            List.of(intent),
            confidence
        );
        return Result.success(OrchestrationResult.clarification(prompt));
    }

    /**
     * Handles the slot-filling flow for booking-related intents.
     */
    private Result<OrchestrationResult> handleSlotFillingFlow(
        Conversation conversation,
        Intent intent,
        Map<String, String> newSlots
    ) {
        // Merge new slots with accumulated slots
        ConversationSlot currentSlots = conversation.getAccumulatedSlots();
        if (newSlots != null && !newSlots.isEmpty()) {
            currentSlots = currentSlots.merge(ConversationSlot.of(newSlots));
        }

        // Validate slots
        Result<ConversationSlot> validationResult = slotValidator.validateSlots(
            conversation.getTenantId(),
            intent,
            currentSlots
        );

        if (validationResult.isFailure()) {
            // Generate clarification for validation error
            String errorMessage = validationResult.getError().orElse("Validation failed");
            // Try to extract slot name and value from error message
            ClarificationPrompt prompt = ClarificationPrompt.forLowConfidence(
                messages.validationErrorPrefix() + errorMessage,
                "retry_slot"
            );
            return Result.success(OrchestrationResult.clarification(prompt));
        }

        // Check if slot-filling is complete
        List<String> missingSlots = slotFillingEngine.identifyMissingSlots(intent, currentSlots);

        if (missingSlots.isEmpty()) {
            // All slots filled - proceed to confirmation
            return Result.success(OrchestrationResult.proceed(
                messages.allSlotsFilledMessage(),
                ConversationAction.PROCEED_TO_CONFIRMATION,
                ConversationState.CONFIRMATION
            ));
        }

        // Determine next slot to request
        String nextSlot = slotFillingEngine.determineNextSlotToRequest(
            missingSlots,
            conversation.getContext(properties.getRecentTurnsCount())
        );

        if (nextSlot == null) {
            // Should not happen, but handle gracefully
            return Result.success(OrchestrationResult.proceed(
                messages.slotFillingFallbackMessage(),
                ConversationAction.CONTINUE_SLOT_FILLING,
                ConversationState.SLOT_FILLING
            ));
        }

        // Generate clarification for missing slot
        ClarificationPrompt prompt = clarificationStrategy.generateSlotClarification(
            nextSlot,
            intent,
            conversation.getContext(properties.getRecentTurnsCount())
        );

        return Result.success(OrchestrationResult.proceed(
            prompt.question(),
            ConversationAction.CONTINUE_SLOT_FILLING,
            ConversationState.SLOT_FILLING
        ));
    }

    @Override
    public ConversationAction determineNextAction(Conversation conversation) {
        if (conversation == null) {
            return ConversationAction.WAIT;
        }

        ConversationState state = conversation.getState();

        // Terminal states
        if (state == ConversationState.GOODBYE) {
            return ConversationAction.END_CONVERSATION;
        }

        if (state == ConversationState.ESCALATION) {
            return ConversationAction.ESCALATE;
        }

        // Check if ready to execute
        Intent currentIntent = conversation.getContext(1).getCurrentIntent();
        if (currentIntent != null && currentIntent.requiresSlotFilling()) {
            if (isReadyToExecute(conversation)) {
                return switch (currentIntent.getType()) {
                    case BOOK_APPOINTMENT -> ConversationAction.EXECUTE_BOOKING;
                    case RESCHEDULE -> ConversationAction.EXECUTE_RESCHEDULE;
                    case CANCEL -> ConversationAction.EXECUTE_CANCEL;
                    default -> ConversationAction.WAIT;
                };
            } else {
                return ConversationAction.CONTINUE_SLOT_FILLING;
            }
        }

        // Default action based on state
        return switch (state) {
            case GREETING, INFO_QUERY -> ConversationAction.PROVIDE_INFORMATION;
            case SLOT_FILLING -> ConversationAction.CONTINUE_SLOT_FILLING;
            case CONFIRMATION -> ConversationAction.PROCEED_TO_CONFIRMATION;
            default -> ConversationAction.WAIT;
        };
    }

    @Override
    public boolean isReadyToExecute(Conversation conversation) {
        if (conversation == null) {
            return false;
        }

        Intent currentIntent = conversation.getContext(1).getCurrentIntent();
        if (currentIntent == null || !currentIntent.requiresSlotFilling()) {
            return false;
        }

        ConversationSlot currentSlots = conversation.getAccumulatedSlots();

        // Check if all required slots are filled
        boolean slotsComplete = slotFillingEngine.isSlotFillingComplete(currentIntent, currentSlots);

        // Check if slots are valid
        Result<ConversationSlot> validationResult = slotValidator.validateSlots(
            conversation.getTenantId(),
            currentIntent,
            currentSlots
        );

        return slotsComplete && validationResult.isSuccess();
    }
}
