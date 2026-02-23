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
        ConversationSlot.CUSTOMER_NAME, "Jak mam się do Pana/Pani zwracać?",
        ConversationSlot.CUSTOMER_PHONE, "Jaki numer telefonu mam wpisać?",
        ConversationSlot.CUSTOMER_EMAIL, "Jaki adres e-mail mam wpisać?",
        ConversationSlot.SERVICE_TYPE, "Jakiego rodzaju usługa Pana/Panią interesuje?",
        ConversationSlot.DATETIME_ISO, "Na kiedy chce Pan/Pani umówić wizytę?",
        ConversationSlot.PREFERRED_DATE, "Jaka data byłaby dla Pana/Pani najlepsza?",
        ConversationSlot.PREFERRED_TIME, "O której godzinie woli Pan/Pani przyjść?"
    );

    @Override
    public ClarificationPrompt generateSlotClarification(
        String slotName,
        Intent intent,
        ConversationContext context
    ) {
        String promptText = SLOT_PROMPTS.getOrDefault(
            slotName,
            String.format("Czy może Pan/Pani podać %s?", slotName.replace("_", " "))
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
            promptText = "Przepraszam, nie zrozumiałem. Jak mogę pomóc?";
        } else if (possibleIntents.size() == 1) {
            Intent intent = possibleIntents.getFirst();
            promptText = String.format(
                "Chcę się upewnić — chce Pan/Pani %s. Czy dobrze rozumiem?",
                getIntentDescription(intent.getType())
            );
        } else {
            promptText = "Nie jestem pewien, co chce Pan/Pani zrobić. Czy chce Pan/Pani umówić, przełożyć czy odwołać wizytę?";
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
                String.format("Przepraszam, '%s' to nieprawidłowy numer telefonu. " +
                    "Czy może Pan/Pani podać numer w formacie np. 555-1234 lub (555) 123-4567?",
                    invalidValue);
            case ConversationSlot.CUSTOMER_EMAIL ->
                String.format("Przepraszam, '%s' to nieprawidłowy adres e-mail. " +
                    "Czy może Pan/Pani podać poprawny adres?",
                    invalidValue);
            case ConversationSlot.DATETIME_ISO ->
                "Przepraszam, nie rozumiem podanej daty i godziny. " +
                    "Kiedy chce Pan/Pani umówić wizytę? " +
                    "Na przykład: 'jutro o 14:00' lub 'w poniedziałek o 10:00'.";
            default ->
                String.format("Przepraszam, wartość '%s' jest nieprawidłowa dla pola %s. %s",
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
            case BOOK_APPOINTMENT -> "umówić wizytę";
            case RESCHEDULE -> "przełożyć wizytę";
            case CANCEL -> "odwołać wizytę";
            case INFO_QUERY -> "uzyskać informacje";
            case GREETING -> "przywitać się";
            case GOODBYE -> "zakończyć rozmowę";
            case ESCALATE -> "porozmawiać z konsultantem";
            case CLARIFICATION -> "wyjaśnić coś";
            case UNKNOWN -> "pomóc Panu/Pani z czymś";
        };
    }
}
