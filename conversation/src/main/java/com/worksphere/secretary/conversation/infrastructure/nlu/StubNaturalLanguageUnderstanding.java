package com.worksphere.secretary.conversation.infrastructure.nlu;

import com.worksphere.secretary.conversation.domain.model.Confidence;
import com.worksphere.secretary.conversation.domain.model.ConversationContext;
import com.worksphere.secretary.conversation.domain.model.Intent;
import com.worksphere.secretary.conversation.domain.model.IntentType;
import com.worksphere.secretary.conversation.domain.service.nlu.NLUResult;
import com.worksphere.secretary.conversation.domain.service.nlu.NaturalLanguageUnderstanding;
import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Stub implementation of NaturalLanguageUnderstanding for Stage 5.3.
 * <p>
 * Uses simple rule-based keyword matching for intent recognition.
 * This will be replaced with actual LLM integration in Stage 6.
 * <p>
 * Limitations:
 * - No slot extraction from text (returns empty map)
 * - Simple keyword matching for intent recognition
 * - Fixed confidence scores
 * - No context-aware processing
 */
public class StubNaturalLanguageUnderstanding implements NaturalLanguageUnderstanding {

    // Keyword patterns for intent recognition
    private static final Map<IntentType, List<Pattern>> INTENT_PATTERNS = Map.of(
        IntentType.GREETING, List.of(
            Pattern.compile("\\b(hello|hi|hey|good morning|good afternoon|good evening)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(cześć|hej|siema|witam|dzień dobry|dobry wieczór|dobry ranek)\\b", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS)
        ),
        IntentType.GOODBYE, List.of(
            Pattern.compile("\\b(bye|goodbye|see you|talk to you later|have a good day)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(do widzenia|pa|na razie|do zobaczenia|żegnaj|do następnego razu|do następnej)\\b", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS)
        ),
        IntentType.BOOK_APPOINTMENT, List.of(
            Pattern.compile("\\b(book|schedule|make|create|set up|arrange)\\b.*\\b(appointment|reservation|booking)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(i want to|i'd like to|can i)\\b.*\\b(book|schedule)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(appointment|booking)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(zarezerwować|zarezerwuj|zarezerwowania)\\b.*\\b(wizytę|wizyta|termin)\\b", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS),
            Pattern.compile("\\b(umówić się|umów mnie|chcę się umówić|chciałbym się umówić|chciałabym się umówić)\\b", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS),
            Pattern.compile("\\b(wizytę|wizyta|termin|rezerwacja|rezerwację)\\b", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS)
        ),
        IntentType.RESCHEDULE, List.of(
            Pattern.compile("\\b(reschedule|change|move|modify)\\b.*\\b(appointment|booking|reservation)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(reschedule|change the time)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(przełożyć|przenieść|zmienić|przestawić)\\b.*\\b(wizytę|termin|rezerwację)\\b", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS),
            Pattern.compile("\\b(przełożyć|zmienić termin)\\b", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS)
        ),
        IntentType.CANCEL, List.of(
            Pattern.compile("\\b(cancel|delete|remove)\\b.*\\b(appointment|booking|reservation)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(cancel|cancellation)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(anulować|odwołać|zrezygnować|skasować)\\b.*\\b(wizytę|termin|rezerwację)\\b", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS),
            Pattern.compile("\\b(anulować|odwołać|rezygnuję|anulacja|odwołanie)\\b", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS)
        ),
        IntentType.ESCALATE, List.of(
            Pattern.compile("\\b(speak to|talk to|connect me|transfer me)\\b.*\\b(human|person|agent|representative|someone)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(human|representative|agent)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(porozmawiać z|połącz mnie z|przełącz do|chcę rozmawiać z)\\b.*\\b(konsultantem|pracownikiem|człowiekiem|osobą)\\b", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS),
            Pattern.compile("\\b(konsultant|pracownik|człowiek)\\b", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS)
        ),
        IntentType.INFO_QUERY, List.of(
            Pattern.compile("\\b(what|when|where|how|tell me|information about)\\b.*\\b(hours|services|pricing|location|available)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(hours|services|pricing|cost|price)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(jakie|kiedy|gdzie|jak|powiedz mi|informacja o)\\b.*\\b(godziny|usługi|ceny|cennik|lokalizacja|dostępne)\\b", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS),
            Pattern.compile("\\b(godziny|godziny otwarcia|usługi|ceny|cennik|ile kosztuje|koszt|adres)\\b", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS)
        )
    );

    // Default responses for each intent type
    private static final Map<IntentType, String> DEFAULT_RESPONSES = Map.of(
        IntentType.GREETING,         "Dzień dobry! W czym mogę pomóc?",
        IntentType.GOODBYE,          "Dziękuję za rozmowę. Miłego dnia!",
        IntentType.ESCALATE,         "Połączę Cię z jednym z naszych pracowników.",
        IntentType.INFO_QUERY,       "Chętnie udzielę informacji.",
        IntentType.BOOK_APPOINTMENT, "Chętnie pomogę w rezerwacji wizyty.",
        IntentType.RESCHEDULE,       "Pomogę zmienić termin wizyty.",
        IntentType.CANCEL,           "Pomogę anulować wizytę."
    );

    @Override
    public Result<NLUResult> analyze(String transcript, ConversationContext context, TenantId tenantId) {
        if (transcript == null || transcript.isBlank()) {
            return Result.failure("Transcript cannot be empty");
        }

        // Recognize intent using keyword matching
        IntentType recognizedIntentType = recognizeIntent(transcript);
        Intent intent = Intent.of(recognizedIntentType);

        // Calculate confidence based on pattern match quality
        Confidence confidence = calculateConfidence(transcript, recognizedIntentType);

        // Extract slots (stub implementation returns empty map)
        Map<String, String> extractedSlots = extractSlots(transcript, recognizedIntentType);

        // Get suggested response
        String suggestedResponse = DEFAULT_RESPONSES.get(recognizedIntentType);

        NLUResult result = NLUResult.withResponse(intent, extractedSlots, confidence, suggestedResponse);
        return Result.success(result);
    }

    /**
     * Recognizes intent using simple keyword pattern matching.
     * <p>
     * Patterns are checked in specific order: more specific patterns first
     * to avoid false matches (e.g., "cancel appointment" before "appointment").
     */
    private IntentType recognizeIntent(String transcript) {
        String normalizedText = transcript.toLowerCase().trim();

        // Check in specific order: more specific patterns first
        IntentType[] checkOrder = {
            IntentType.GOODBYE,      // "goodbye", "bye" - very specific
            IntentType.GREETING,     // "hello", "hi" - very specific
            IntentType.ESCALATE,     // "speak to human" - specific
            IntentType.RESCHEDULE,   // "reschedule appointment" - must check before BOOK
            IntentType.CANCEL,       // "cancel appointment" - must check before BOOK
            IntentType.BOOK_APPOINTMENT, // "book appointment" - check after cancel/reschedule
            IntentType.INFO_QUERY    // General queries - least specific
        };

        for (IntentType intentType : checkOrder) {
            List<Pattern> patterns = INTENT_PATTERNS.get(intentType);
            if (patterns != null) {
                for (Pattern pattern : patterns) {
                    if (pattern.matcher(normalizedText).find()) {
                        return intentType;
                    }
                }
            }
        }

        // Default to INFO_QUERY if no match found
        return IntentType.INFO_QUERY;
    }

    /**
     * Calculates confidence score based on pattern match quality.
     * <p>
     * Stub implementation:
     * - High confidence (0.9) for greeting/goodbye (simple patterns)
     * - Medium-high confidence (0.7) for booking-related intents
     * - Medium confidence (0.5) for info queries (catch-all)
     */
    private Confidence calculateConfidence(String transcript, IntentType intentType) {
        return switch (intentType) {
            case GREETING, GOODBYE -> Confidence.of(0.9);
            case BOOK_APPOINTMENT, RESCHEDULE, CANCEL, ESCALATE -> Confidence.of(0.7);
            case INFO_QUERY -> Confidence.of(0.5);
            case CLARIFICATION, UNKNOWN -> Confidence.of(0.3);
        };
    }

    /**
     * Extracts slots from transcript.
     * <p>
     * Stub implementation: Returns empty map.
     * Actual slot extraction will be implemented with LLM in Stage 6.
     */
    private Map<String, String> extractSlots(String transcript, IntentType intentType) {
        // TODO: Stage 6 - Implement actual slot extraction with LLM
        return Collections.emptyMap();
    }
}
