package com.worksphere.secretary.conversation.domain.service.nlu;

import com.worksphere.secretary.conversation.domain.model.Confidence;
import com.worksphere.secretary.conversation.domain.model.Intent;
import com.worksphere.secretary.conversation.domain.model.SuggestedAction;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Result of Natural Language Understanding analysis.
 * <p>
 * Contains the recognized intent, extracted slots, confidence score,
 * optionally a suggested response text, suggested action, and list of
 * slots that need clarification.
 *
 * @param intent              The recognized intent
 * @param extractedSlots      Map of slot names to extracted values
 * @param confidence          The confidence score for the recognition
 * @param suggestedResponse   Optional suggested response text (may be null)
 * @param suggestedAction     Optional suggested action from LLM (may be null, defaults to NONE)
 * @param needsClarification  List of slot names that need clarification (never null)
 */
public record NLUResult(
    Intent intent,
    Map<String, String> extractedSlots,
    Confidence confidence,
    String suggestedResponse,
    SuggestedAction suggestedAction,
    List<String> needsClarification
) {
    /**
     * Creates a complete NLU result with all fields.
     *
     * @param intent              the recognized intent
     * @param extractedSlots      the extracted slots
     * @param confidence          the confidence score
     * @param suggestedResponse   the suggested response text
     * @param suggestedAction     the suggested action
     * @param needsClarification  list of slots needing clarification
     * @return a new NLUResult
     */
    public static NLUResult complete(
        Intent intent,
        Map<String, String> extractedSlots,
        Confidence confidence,
        String suggestedResponse,
        SuggestedAction suggestedAction,
        List<String> needsClarification
    ) {
        return new NLUResult(intent, extractedSlots, confidence, suggestedResponse,
            suggestedAction, needsClarification);
    }

    /**
     * Creates an NLU result with no suggested response (backward compatible).
     *
     * @param intent         the recognized intent
     * @param extractedSlots the extracted slots
     * @param confidence     the confidence score
     * @return a new NLUResult
     */
    public static NLUResult of(Intent intent, Map<String, String> extractedSlots, Confidence confidence) {
        return new NLUResult(intent, extractedSlots, confidence, null,
            SuggestedAction.NONE, Collections.emptyList());
    }

    /**
     * Creates an NLU result with a suggested response (backward compatible).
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
        return new NLUResult(intent, extractedSlots, confidence, suggestedResponse,
            SuggestedAction.NONE, Collections.emptyList());
    }
}
