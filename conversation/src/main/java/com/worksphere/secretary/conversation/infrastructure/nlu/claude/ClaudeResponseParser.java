package com.worksphere.secretary.conversation.infrastructure.nlu.claude;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.worksphere.secretary.conversation.domain.model.Confidence;
import com.worksphere.secretary.conversation.domain.model.Intent;
import com.worksphere.secretary.conversation.domain.model.IntentType;
import com.worksphere.secretary.conversation.domain.service.nlu.NLUResult;
import com.worksphere.secretary.conversation.infrastructure.nlu.claude.dto.ClaudeNLUResponse;
import com.worksphere.secretary.domain.core.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.Map;

/**
 * Parses Claude API responses into NLUResult domain objects.
 * Handles JSON extraction, validation, and error recovery.
 */
@Component
public class ClaudeResponseParser {

    private static final Logger logger = LoggerFactory.getLogger(ClaudeResponseParser.class);

    private final ObjectMapper objectMapper;

    public ClaudeResponseParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * Parses a ChatResponse from Claude API into an NLUResult.
     *
     * @param response the Claude API response
     * @return Result containing NLUResult or error
     */
    public Result<NLUResult> parse(ChatResponse response) {
        try {
            String content = extractContent(response);
            ClaudeNLUResponse claudeResponse = parseJson(content);
            return Result.success(mapToNLUResult(claudeResponse));
        } catch (Exception e) {
            logger.error("Failed to parse Claude response: {}", e.getMessage(), e);
            return Result.failure("Failed to parse Claude response: " + e.getMessage());
        }
    }

    /**
     * Extracts text content from ChatResponse.
     */
    private String extractContent(ChatResponse response) {
        if (response == null || response.getResults().isEmpty()) {
            throw new IllegalArgumentException("ChatResponse or results are null/empty");
        }

        var generation = response.getResults().getFirst();
        String content = generation.getOutput().getText();

        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("Response content is empty");
        }

        return content.trim();
    }

    /**
     * Parses JSON content into ClaudeNLUResponse DTO.
     * Handles JSON wrapped in markdown code blocks (```json ... ```).
     */
    private ClaudeNLUResponse parseJson(String content) throws JsonProcessingException {
        String jsonContent = extractJsonFromContent(content);

        try {
            return objectMapper.readValue(jsonContent, ClaudeNLUResponse.class);
        } catch (JsonProcessingException e) {
            logger.warn("Failed to parse Claude response as JSON: {}", content);
            throw e;
        }
    }

    /**
     * Extracts JSON from content, handling markdown code blocks.
     * Supports formats:
     * - Plain JSON: {"intent": "GREETING", ...}
     * - Markdown: ```json\n{...}\n```
     * - Markdown: ```\n{...}\n```
     */
    private String extractJsonFromContent(String content) {
        content = content.trim();

        // Handle markdown code blocks
        if (content.startsWith("```")) {
            // Remove opening marker (```json or ```)
            int startIndex = content.indexOf('\n');
            if (startIndex == -1) {
                throw new IllegalArgumentException("Invalid markdown code block format");
            }

            // Remove closing marker
            int endIndex = content.lastIndexOf("```");
            if (endIndex <= startIndex) {
                throw new IllegalArgumentException("Invalid markdown code block format");
            }

            content = content.substring(startIndex + 1, endIndex).trim();
        }

        return content;
    }

    /**
     * Maps ClaudeNLUResponse DTO to domain NLUResult.
     */
    private NLUResult mapToNLUResult(ClaudeNLUResponse response) {
        Intent intent = mapIntent(response.intent());
        Map<String, String> slots = response.extractedSlots() != null
                ? response.extractedSlots()
                : Collections.emptyMap();
        Confidence confidence = mapConfidence(response.confidence());
        String suggestedResponse = response.suggestedResponse();

        return NLUResult.withResponse(intent, slots, confidence, suggestedResponse);
    }

    /**
     * Maps intent string to Intent domain object.
     * Falls back to UNKNOWN for invalid values.
     */
    private Intent mapIntent(String intentString) {
        if (intentString == null || intentString.isBlank()) {
            logger.warn("Intent string is null or empty, defaulting to UNKNOWN");
            return Intent.unknown();
        }

        try {
            IntentType type = IntentType.valueOf(intentString.toUpperCase().trim());
            return Intent.of(type);
        } catch (IllegalArgumentException e) {
            logger.warn("Invalid intent type '{}', defaulting to UNKNOWN", intentString);
            return Intent.unknown();
        }
    }

    /**
     * Maps confidence double to Confidence domain object.
     * Clamps values to valid range [0.0, 1.0].
     */
    private Confidence mapConfidence(double confidenceValue) {
        // Clamp to valid range
        if (confidenceValue < 0.0) {
            logger.warn("Confidence {} is below 0.0, clamping to 0.0", confidenceValue);
            confidenceValue = 0.0;
        } else if (confidenceValue > 1.0) {
            logger.warn("Confidence {} is above 1.0, clamping to 1.0", confidenceValue);
            confidenceValue = 1.0;
        }

        return Confidence.of(confidenceValue);
    }
}
