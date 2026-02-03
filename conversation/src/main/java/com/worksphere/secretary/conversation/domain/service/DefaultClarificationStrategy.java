package com.worksphere.secretary.conversation.domain.service;

import com.worksphere.secretary.conversation.domain.model.*;

import java.util.List;
import java.util.Map;

/**
 * Default implementation of ClarificationStrategy.
 * <p>
 * Generates user-friendly clarification prompts for missing slots,
 * validation errors, and low confidence intent recognition.
 */
public class DefaultClarificationStrategy implements ClarificationStrategy {

    // User-friendly prompts for each slot
    private static final Map<String, String> SLOT_PROMPTS = Map.of(
        ConversationSlot.CUSTOMER_NAME, "May I have your name, please?",
        ConversationSlot.CUSTOMER_PHONE, "What phone number should I use to contact you?",
        ConversationSlot.CUSTOMER_EMAIL, "What email address should I use to contact you?",
        ConversationSlot.SERVICE_TYPE, "What type of service are you interested in?",
        ConversationSlot.DATETIME_ISO, "When would you like to schedule this appointment?",
        ConversationSlot.PREFERRED_DATE, "What date would work best for you?",
        ConversationSlot.PREFERRED_TIME, "What time would be convenient for you?"
    );

    @Override
    public ClarificationPrompt generateSlotClarification(
        String slotName,
        Intent intent,
        ConversationContext context
    ) {
        String promptText = SLOT_PROMPTS.getOrDefault(
            slotName,
            String.format("Could you please provide %s?", slotName.replace("_", " "))
        );

        return ClarificationPrompt.forMissingSlot(
            slotName,
            promptText,
            "continue_slot_filling"
        );
    }

    @Override
    public ClarificationPrompt generateIntentClarification(
        List<Intent> possibleIntents,
        Confidence confidence
    ) {
        String promptText;

        if (possibleIntents.isEmpty()) {
            promptText = "I'm not sure I understood. Could you please tell me how I can help you today?";
        } else if (possibleIntents.size() == 1) {
            Intent intent = possibleIntents.getFirst();
            promptText = String.format(
                "Just to confirm, you'd like to %s. Is that correct?",
                getIntentDescription(intent.getType())
            );
        } else {
            promptText = "I'm not quite sure what you'd like to do. Are you looking to book, reschedule, or cancel an appointment?";
        }

        return ClarificationPrompt.forLowConfidence(
            promptText,
            "clarify_intent"
        );
    }

    @Override
    public ClarificationPrompt generateValidationClarification(
        String slotName,
        String invalidValue,
        String validationError
    ) {
        String promptText = switch (slotName) {
            case ConversationSlot.CUSTOMER_PHONE ->
                String.format("I'm sorry, '%s' doesn't appear to be a valid phone number. " +
                    "Could you please provide your phone number in a format like 555-1234 or (555) 123-4567?",
                    invalidValue);
            case ConversationSlot.CUSTOMER_EMAIL ->
                String.format("I'm sorry, '%s' doesn't appear to be a valid email address. " +
                    "Could you please provide a valid email address?",
                    invalidValue);
            case ConversationSlot.DATETIME_ISO ->
                "I'm sorry, I couldn't understand the date and time. " +
                    "Could you please specify when you'd like the appointment? " +
                    "For example, 'tomorrow at 2pm' or 'next Monday at 10am'.";
            default ->
                String.format("I'm sorry, the value '%s' is not valid for %s. %s",
                    invalidValue, slotName.replace("_", " "), validationError);
        };

        return ClarificationPrompt.forInvalidSlot(
            slotName,
            invalidValue,
            promptText,
            "retry_slot"
        );
    }

    /**
     * Gets a user-friendly description of an intent type.
     */
    private String getIntentDescription(IntentType intentType) {
        return switch (intentType) {
            case BOOK_APPOINTMENT -> "book an appointment";
            case RESCHEDULE -> "reschedule an appointment";
            case CANCEL -> "cancel an appointment";
            case INFO_QUERY -> "get some information";
            case GREETING -> "say hello";
            case GOODBYE -> "end the conversation";
            case ESCALATE -> "speak with a team member";
            case CLARIFICATION -> "clarify something";
            case UNKNOWN -> "help you with something";
        };
    }
}
