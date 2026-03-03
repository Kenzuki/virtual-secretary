package com.worksphere.secretary.conversation.domain.service;

import com.worksphere.secretary.conversation.config.ConversationMessageProperties;
import com.worksphere.secretary.conversation.domain.model.*;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Default implementation of ClarificationStrategy.
 * <p>
 * Generates user-friendly clarification prompts for missing slots,
 * validation errors, and low confidence intent recognition.
 */
public class DefaultClarificationStrategy implements ClarificationStrategy {

    private final ConversationMessageProperties messages;
    private final Map<String, String> slotPrompts;

    public DefaultClarificationStrategy(ConversationMessageProperties messages) {
        this.messages = Objects.requireNonNull(messages, "ConversationMessageProperties cannot be null");
        this.slotPrompts = Map.of(
            ConversationSlot.CUSTOMER_NAME, messages.slotPromptCustomerName(),
            ConversationSlot.CUSTOMER_PHONE, messages.slotPromptCustomerPhone(),
            ConversationSlot.CUSTOMER_EMAIL, messages.slotPromptCustomerEmail(),
            ConversationSlot.SERVICE_TYPE, messages.slotPromptServiceType(),
            ConversationSlot.DATETIME_ISO, messages.slotPromptDatetimeIso(),
            ConversationSlot.PREFERRED_DATE, messages.slotPromptPreferredDate(),
            ConversationSlot.PREFERRED_TIME, messages.slotPromptPreferredTime()
        );
    }

    @Override
    public ClarificationPrompt generateSlotClarification(
        String slotName,
        Intent intent,
        ConversationContext context
    ) {
        String promptText = slotPrompts.getOrDefault(
            slotName,
            String.format(messages.slotPromptGenericFormat(), slotName.replace("_", " "))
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
            promptText = messages.intentClarificationUnknown();
        } else if (possibleIntents.size() == 1) {
            Intent intent = possibleIntents.getFirst();
            promptText = String.format(
                messages.intentClarificationSingleFormat(),
                getIntentDescription(intent.getType())
            );
        } else {
            promptText = messages.intentClarificationMultiple();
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
                String.format(messages.validationPhoneErrorFormat(), invalidValue);
            case ConversationSlot.CUSTOMER_EMAIL ->
                String.format(messages.validationEmailErrorFormat(), invalidValue);
            case ConversationSlot.DATETIME_ISO ->
                messages.validationDatetimeError();
            default ->
                String.format(messages.validationGenericErrorFormat(),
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
            case BOOK_APPOINTMENT -> messages.intentDescBookAppointment();
            case RESCHEDULE -> messages.intentDescReschedule();
            case CANCEL -> messages.intentDescCancel();
            case INFO_QUERY -> messages.intentDescInfoQuery();
            case GREETING -> messages.intentDescGreeting();
            case GOODBYE -> messages.intentDescGoodbye();
            case ESCALATE -> messages.intentDescEscalate();
            case CLARIFICATION -> messages.intentDescClarification();
            case UNKNOWN -> messages.intentDescUnknown();
        };
    }
}
