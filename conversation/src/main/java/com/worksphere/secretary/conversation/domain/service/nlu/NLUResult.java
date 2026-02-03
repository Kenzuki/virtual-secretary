package com.worksphere.secretary.conversation.domain.service.nlu;

import com.worksphere.secretary.conversation.domain.model.Confidence;
import com.worksphere.secretary.conversation.domain.model.Intent;

import java.util.Map;

/**
 * Result of Natural Language Understanding analysis.
 * <p>
 * Contains the recognized intent, extracted slots, confidence score,
 * and optionally a suggested response text.
 *
 * @param intent            The recognized intent
 * @param extractedSlots    Map of slot names to extracted values
 * @param confidence        The confidence score for the recognition
 * @param suggestedResponse Optional suggested response text (may be null)
 */
public record NLUResult(
    Intent intent,
    Map<String, String> extractedSlots,
    Confidence confidence,
    String suggestedResponse
) {
    /**
     * Creates an NLU result with no suggested response.
     *
     * @param intent         the recognized intent
     * @param extractedSlots the extracted slots
     * @param confidence     the confidence score
     * @return a new NLUResult
     */
    public static NLUResult of(Intent intent, Map<String, String> extractedSlots, Confidence confidence) {
        return new NLUResult(intent, extractedSlots, confidence, null);
    }

    /**
     * Creates an NLU result with a suggested response.
     *
     * @param intent            the recognized intent
     * @param extractedSlots    the extracted slots
     * @param confidence        the confidence score
     * @param suggestedResponse the suggested response text
     * @return a new NLUResult
     */
    public static NLUResult withResponse(
        Intent intent,
        Map<String, String> extractedSlots,
        Confidence confidence,
        String suggestedResponse
    ) {
        return new NLUResult(intent, extractedSlots, confidence, suggestedResponse);
    }
}
