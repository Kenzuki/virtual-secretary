package com.worksphere.secretary.conversation.infrastructure.nlu.claude;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.worksphere.secretary.conversation.config.ConversationMessageProperties;
import com.worksphere.secretary.conversation.domain.model.Confidence;
import com.worksphere.secretary.conversation.domain.model.Intent;
import com.worksphere.secretary.conversation.domain.model.IntentType;
import com.worksphere.secretary.conversation.domain.model.SuggestedAction;
import com.worksphere.secretary.conversation.domain.service.nlu.NLUResult;
import com.worksphere.secretary.conversation.infrastructure.nlu.claude.dto.ClaudeNLUResponse;
import com.worksphere.secretary.conversation.infrastructure.nlu.claude.dto.EnhancedClaudeNLUResponse;
import com.worksphere.secretary.conversation.infrastructure.nlu.claude.metrics.ParsingMetrics;
import com.worksphere.secretary.domain.core.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses Claude API responses into NLUResult domain objects.
 * <p>
 * Implements a 4-level fallback strategy:
 * <ol>
 *   <li>Enhanced parsing - new format with all fields</li>
 *   <li>Legacy parsing - old format for backward compatibility</li>
 *   <li>Partial extraction - regex-based field extraction</li>
 *   <li>Complete fallback - return safe default response</li>
 * </ol>
 */
@Component
public class ClaudeResponseParser {

    private static final Logger logger = LoggerFactory.getLogger(ClaudeResponseParser.class);

    private static final Pattern INTENT_PATTERN = Pattern.compile("\"intent\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern CONFIDENCE_PATTERN = Pattern.compile("\"confidence\"\\s*:\\s*([0-9.]+)");

    private final ObjectMapper objectMapper;
    private final ParsingMetrics metrics;
    private final ConversationMessageProperties messages;

    public ClaudeResponseParser(ObjectMapper objectMapper, ParsingMetrics metrics, ConversationMessageProperties messages) {
        this.objectMapper = objectMapper;
        this.metrics = metrics;
        this.messages = messages;
    }

    /**
     * Parses a ChatResponse from Claude API into an NLUResult.
     * <p>
     * Uses a 4-level fallback strategy to handle various response formats
     * and gracefully degrade when parsing fails.
     *
     * @param response the Claude API response
     * @return Result containing NLUResult or error
     */
    public Result<NLUResult> parse(ChatResponse response) {
        try {
            String content = extractContent(response);

            // Level 1: Try full enhanced parsing
            Optional<NLUResult> enhancedResult = tryEnhancedParsing(content);
            if (enhancedResult.isPresent()) {
                metrics.recordEnhancedSuccess();
                return Result.success(enhancedResult.get());
            }

            // Level 2: Try legacy parsing
            Optional<NLUResult> legacyResult = tryLegacyParsing(content);
            if (legacyResult.isPresent()) {
                logger.info("Fell back to legacy parsing");
                metrics.recordLegacySuccess();
                return Result.success(legacyResult.get());
            }

            // Level 3: Try partial field extraction (last resort)
            Optional<NLUResult> partialResult = tryPartialExtraction(content);
            if (partialResult.isPresent()) {
                logger.warn("Fell back to partial extraction");
                metrics.recordPartialSuccess();
                return Result.success(partialResult.get());
            }

            // Level 4: Complete fallback - return UNKNOWN intent
            logger.error("All parsing strategies failed, returning fallback");
            metrics.recordFallback();
            return Result.success(createFallbackResult(content));

        } catch (Exception e) {
            logger.error("Catastrophic parsing failure: {}", e.getMessage(), e);
            metrics.recordFallback();
            return Result.failure("Failed to parse Claude response: " + e.getMessage());
        }
    }

    /**
     * Attempts to parse response using enhanced format with all new fields.
     *
     * @param content raw response content
     * @return Optional containing NLUResult if parsing succeeded
     */
    private Optional<NLUResult> tryEnhancedParsing(String content) {
        try {
            String jsonContent = extractJsonFromContent(content);
            EnhancedClaudeNLUResponse response =
                objectMapper.readValue(jsonContent, EnhancedClaudeNLUResponse.class);

            // Validate essential fields
            if (response.intent() == null || response.intent().isBlank()) {
                logger.warn("Enhanced parsing: missing intent field");
                return Optional.empty();
            }

            NLUResult result = mapEnhancedToNLUResult(response);
            return Optional.of(result);

        } catch (JsonProcessingException e) {
            logger.debug("Enhanced parsing failed: {}", e.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Attempts to parse response using legacy format (backward compatibility).
     *
     * @param content raw response content
     * @return Optional containing NLUResult if parsing succeeded
     */
    private Optional<NLUResult> tryLegacyParsing(String content) {
        try {
            String jsonContent = extractJsonFromContent(content);
            ClaudeNLUResponse response =
                objectMapper.readValue(jsonContent, ClaudeNLUResponse.class);

            if (response.intent() == null || response.intent().isBlank()) {
                logger.warn("Legacy parsing: missing intent field");
                return Optional.empty();
            }

            NLUResult result = mapLegacyToNLUResult(response);
            return Optional.of(result);

        } catch (JsonProcessingException e) {
            logger.debug("Legacy parsing failed: {}", e.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Attempts to extract fields using regex patterns (last resort).
     *
     * @param content raw response content
     * @return Optional containing NLUResult if extraction succeeded
     */
    private Optional<NLUResult> tryPartialExtraction(String content) {
        try {
            // Extract fields using regex patterns
            String intent = extractFieldWithRegex(content, INTENT_PATTERN);
            String confidenceStr = extractFieldWithRegex(content, CONFIDENCE_PATTERN);

            if (intent == null) {
                return Optional.empty();
            }

            double confidence = 0.3;
            if (confidenceStr != null) {
                try {
                    confidence = Double.parseDouble(confidenceStr);
                } catch (NumberFormatException e) {
                    logger.debug("Unparseable confidence value '{}', using default 0.3", confidenceStr);
                }
            }

            // Build minimal result
            Intent mappedIntent = mapIntent(intent);
            Confidence conf = mapConfidence(confidence);

            return Optional.of(NLUResult.of(
                mappedIntent,
                Collections.emptyMap(),
                conf
            ));

        } catch (Exception e) {
            logger.debug("Partial extraction failed: {}", e.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Creates a complete fallback result when all parsing strategies fail.
     *
     * @param content the original content (for logging)
     * @return a safe default NLUResult
     */
    private NLUResult createFallbackResult(String content) {
        logger.error("Using complete fallback for content: {}",
            content.length() > 100 ? content.substring(0, 100) + "..." : content);

        return NLUResult.complete(
            Intent.unknown(),
            Collections.emptyMap(),
            Confidence.of(0.1),
            messages.parserFallbackMessage(),
            SuggestedAction.TRANSFER_HUMAN,
            List.of("user_intent")
        );
    }

    /**
     * Extracts a field value using a regex pattern.
     *
     * @param content the content to search
     * @param pattern the regex pattern
     * @return extracted value or null if not found
     */
    private String extractFieldWithRegex(String content, Pattern pattern) {
        Matcher matcher = pattern.matcher(content);
        if (matcher.find()) {
            return matcher.group(1);
        }
        return null;
    }

    /**
     * Maps EnhancedClaudeNLUResponse to NLUResult.
     *
     * @param response the enhanced DTO
     * @return domain NLUResult
     */
    private NLUResult mapEnhancedToNLUResult(EnhancedClaudeNLUResponse response) {
        Intent intent = mapIntent(response.intent());
        Map<String, String> slots = response.getSlots();
        Confidence confidence = mapConfidence(response.confidence());
        String replyText = response.getReplyText();
        SuggestedAction action = SuggestedAction.fromString(response.getActionOrDefault());
        List<String> clarifications = response.getClarificationsOrEmpty();

        return NLUResult.complete(intent, slots, confidence, replyText, action, clarifications);
    }

    /**
     * Maps legacy ClaudeNLUResponse to NLUResult (backward compatible).
     *
     * @param response the legacy DTO
     * @return domain NLUResult
     */
    private NLUResult mapLegacyToNLUResult(ClaudeNLUResponse response) {
        Intent intent = mapIntent(response.intent());
        Map<String, String> slots = response.extractedSlots() != null ?
            response.extractedSlots() : Collections.emptyMap();
        Confidence confidence = mapConfidence(response.confidence());
        String suggestedResponse = response.suggestedResponse();

        return NLUResult.complete(
            intent, slots, confidence, suggestedResponse,
            SuggestedAction.NONE,  // Default for legacy
            Collections.emptyList()
        );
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
