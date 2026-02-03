package com.worksphere.secretary.conversation.domain.service;

import com.worksphere.secretary.conversation.domain.model.Confidence;
import com.worksphere.secretary.conversation.domain.model.ConversationContext;
import com.worksphere.secretary.conversation.domain.model.Intent;

import java.util.List;

/**
 * Domain service interface for generating clarification prompts.
 * <p>
 * Responsible for creating user-friendly questions when:
 * - Required slots are missing
 * - Slot values are invalid
 * - Intent recognition has low confidence
 */
public interface ClarificationStrategy {

    /**
     * Generates a clarification prompt for a missing slot.
     *
     * @param slotName the name of the missing slot
     * @param intent   the current conversation intent
     * @param context  the conversation context
     * @return a ClarificationPrompt with a user-friendly question
     */
    ClarificationPrompt generateSlotClarification(String slotName, Intent intent, ConversationContext context);

    /**
     * Generates a clarification prompt when intent is ambiguous.
     *
     * @param possibleIntents list of possible intents
     * @param confidence      the confidence score for intent recognition
     * @return a ClarificationPrompt asking the user to clarify their intent
     */
    ClarificationPrompt generateIntentClarification(List<Intent> possibleIntents, Confidence confidence);

    /**
     * Generates a clarification prompt for an invalid slot value.
     *
     * @param slotName        the name of the slot with invalid value
     * @param invalidValue    the invalid value provided
     * @param validationError the validation error message
     * @return a ClarificationPrompt explaining the error and asking for correction
     */
    ClarificationPrompt generateValidationClarification(
        String slotName,
        String invalidValue,
        String validationError
    );
}
