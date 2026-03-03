package com.worksphere.secretary.conversation.infrastructure.nlu.claude;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.worksphere.secretary.conversation.config.ConversationMessageProperties;
import com.worksphere.secretary.conversation.domain.model.IntentType;
import com.worksphere.secretary.conversation.domain.model.SuggestedAction;
import com.worksphere.secretary.conversation.domain.service.nlu.NLUResult;
import com.worksphere.secretary.conversation.infrastructure.nlu.claude.metrics.ParsingMetrics;
import com.worksphere.secretary.domain.core.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ClaudeResponseParserTest {

    private ClaudeResponseParser parser;
    private ObjectMapper objectMapper;
    private ParsingMetrics metrics;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        metrics = new ParsingMetrics();
        parser = new ClaudeResponseParser(objectMapper, metrics, ConversationMessageProperties.withDefaults());
    }

    @Test
    void parse_shouldSucceedWithValidJsonResponse() {
        String jsonResponse = """
                {
                  "intent": "GREETING",
                  "extracted_slots": {},
                  "confidence": 0.95,
                  "suggested_response": "Dzień dobry! Jak mogę pomóc?"
                }
                """;

        ChatResponse response = createChatResponse(jsonResponse);
        Result<NLUResult> result = parser.parse(response);

        assertTrue(result.isSuccess(), "Parse should succeed with valid JSON");
        assertEquals(IntentType.GREETING, result.getValue().orElseThrow().intent().getType());
        assertEquals(0.95, result.getValue().orElseThrow().confidence().asDouble(), 0.001);
        assertEquals("Dzień dobry! Jak mogę pomóc?", result.getValue().orElseThrow().suggestedResponse());
    }

    @Test
    void parse_shouldHandleJsonInMarkdownCodeBlock() {
        String jsonResponse = """
                ```json
                {
                  "intent": "INFO_QUERY",
                  "extracted_slots": {},
                  "confidence": 0.88,
                  "suggested_response": "Test response"
                }
                ```
                """;

        ChatResponse response = createChatResponse(jsonResponse);
        Result<NLUResult> result = parser.parse(response);

        assertTrue(result.isSuccess(), "Parse should succeed with markdown code block");
        assertEquals(IntentType.INFO_QUERY, result.getValue().orElseThrow().intent().getType());
    }

    @Test
    void parse_shouldHandleMarkdownCodeBlockWithoutLanguage() {
        String jsonResponse = """
                ```
                {
                  "intent": "GOODBYE",
                  "extracted_slots": {},
                  "confidence": 0.92,
                  "suggested_response": "Do widzenia!"
                }
                ```
                """;

        ChatResponse response = createChatResponse(jsonResponse);
        Result<NLUResult> result = parser.parse(response);

        assertTrue(result.isSuccess(), "Parse should succeed with generic code block");
        assertEquals(IntentType.GOODBYE, result.getValue().orElseThrow().intent().getType());
    }

    @Test
    void parse_shouldExtractSlotsCorrectly() throws Exception {
        Map<String, String> slots = new HashMap<>();
        slots.put("customer_name", "Jan Kowalski");
        slots.put("service_type", "Haircut");

        String jsonResponse = String.format("""
                {
                  "intent": "BOOK_APPOINTMENT",
                  "extracted_slots": %s,
                  "confidence": 0.85,
                  "suggested_response": "Rozumiem, że chce Pan umówić wizytę."
                }
                """, objectMapper.writeValueAsString(slots));

        ChatResponse response = createChatResponse(jsonResponse);
        Result<NLUResult> result = parser.parse(response);

        assertTrue(result.isSuccess(), "Parse should succeed with slots");
        assertEquals(2, result.getValue().orElseThrow().extractedSlots().size());
        assertEquals("Jan Kowalski", result.getValue().orElseThrow().extractedSlots().get("customer_name"));
        assertEquals("Haircut", result.getValue().orElseThrow().extractedSlots().get("service_type"));
    }

    @Test
    void parse_shouldFallbackToUnknownForInvalidIntent() {
        String jsonResponse = """
                {
                  "intent": "INVALID_INTENT_TYPE",
                  "extracted_slots": {},
                  "confidence": 0.5,
                  "suggested_response": "Test"
                }
                """;

        ChatResponse response = createChatResponse(jsonResponse);
        Result<NLUResult> result = parser.parse(response);

        assertTrue(result.isSuccess(), "Parse should succeed but use UNKNOWN intent");
        assertEquals(IntentType.UNKNOWN, result.getValue().orElseThrow().intent().getType());
    }

    @Test
    void parse_shouldHandleNullIntent() {
        String jsonResponse = """
                {
                  "intent": null,
                  "extracted_slots": {},
                  "confidence": 0.3,
                  "suggested_response": "Test"
                }
                """;

        ChatResponse response = createChatResponse(jsonResponse);
        Result<NLUResult> result = parser.parse(response);

        assertTrue(result.isSuccess(), "Parse should succeed with null intent");
        assertEquals(IntentType.UNKNOWN, result.getValue().orElseThrow().intent().getType());
    }

    @Test
    void parse_shouldClampConfidenceBelow0() {
        String jsonResponse = """
                {
                  "intent": "GREETING",
                  "extracted_slots": {},
                  "confidence": -0.5,
                  "suggested_response": "Test"
                }
                """;

        ChatResponse response = createChatResponse(jsonResponse);
        Result<NLUResult> result = parser.parse(response);

        assertTrue(result.isSuccess(), "Parse should succeed and clamp confidence");
        assertEquals(0.0, result.getValue().orElseThrow().confidence().asDouble(), 0.001);
    }

    @Test
    void parse_shouldClampConfidenceAbove1() {
        String jsonResponse = """
                {
                  "intent": "GREETING",
                  "extracted_slots": {},
                  "confidence": 1.5,
                  "suggested_response": "Test"
                }
                """;

        ChatResponse response = createChatResponse(jsonResponse);
        Result<NLUResult> result = parser.parse(response);

        assertTrue(result.isSuccess(), "Parse should succeed and clamp confidence");
        assertEquals(1.0, result.getValue().orElseThrow().confidence().asDouble(), 0.001);
    }

    @Test
    void parse_shouldFallbackWithMalformedJson() {
        String malformedJson = "{ invalid json }";

        ChatResponse response = createChatResponse(malformedJson);
        Result<NLUResult> result = parser.parse(response);

        // New behavior: graceful degradation instead of failure
        assertTrue(result.isSuccess(), "Parse should succeed with fallback");
        NLUResult nlu = result.getValue().orElseThrow();
        assertEquals(IntentType.UNKNOWN, nlu.intent().getType());
        assertEquals(SuggestedAction.TRANSFER_HUMAN, nlu.suggestedAction());
    }

    @Test
    void parse_shouldFailWithNullResponse() {
        Result<NLUResult> result = parser.parse(null);

        // Null is still a hard failure (can't extract content)
        assertTrue(result.isFailure(), "Parse should fail with null response");
    }

    @Test
    void parse_shouldFallbackWithEmptyContent() {
        ChatResponse response = createChatResponse("");
        Result<NLUResult> result = parser.parse(response);

        // Empty content is a hard failure (can't extract)
        assertTrue(result.isFailure(), "Parse should fail with empty content");
    }

    @Test
    void parse_shouldHandleEmptyExtractedSlots() {
        String jsonResponse = """
                {
                  "intent": "GREETING",
                  "extracted_slots": {},
                  "confidence": 0.9,
                  "suggested_response": "Hello"
                }
                """;

        ChatResponse response = createChatResponse(jsonResponse);
        Result<NLUResult> result = parser.parse(response);

        assertTrue(result.isSuccess(), "Parse should succeed with empty slots");
        assertTrue(result.getValue().orElseThrow().extractedSlots().isEmpty());
    }

    @Test
    void parse_shouldHandleNullExtractedSlots() {
        String jsonResponse = """
                {
                  "intent": "GREETING",
                  "extracted_slots": null,
                  "confidence": 0.9,
                  "suggested_response": "Hello"
                }
                """;

        ChatResponse response = createChatResponse(jsonResponse);
        Result<NLUResult> result = parser.parse(response);

        assertTrue(result.isSuccess(), "Parse should succeed with null slots");
        assertTrue(result.getValue().orElseThrow().extractedSlots().isEmpty());
    }

    @Test
    void parse_shouldHandleAllIntentTypes() {
        IntentType[] intentTypes = IntentType.values();

        for (IntentType intentType : intentTypes) {
            String jsonResponse = String.format("""
                    {
                      "intent": "%s",
                      "extracted_slots": {},
                      "confidence": 0.9,
                      "suggested_response": "Test"
                    }
                    """, intentType.name());

            ChatResponse response = createChatResponse(jsonResponse);
            Result<NLUResult> result = parser.parse(response);

            assertTrue(result.isSuccess(), "Parse should succeed for intent type: " + intentType);
            assertEquals(intentType, result.getValue().orElseThrow().intent().getType(),
                    "Intent type should match: " + intentType);
        }
    }

    @Test
    void parse_shouldBeCaseInsensitiveForIntent() {
        String jsonResponse = """
                {
                  "intent": "book_appointment",
                  "extracted_slots": {},
                  "confidence": 0.85,
                  "suggested_response": "Test"
                }
                """;

        ChatResponse response = createChatResponse(jsonResponse);
        Result<NLUResult> result = parser.parse(response);

        assertTrue(result.isSuccess(), "Parse should succeed with lowercase intent");
        assertEquals(IntentType.BOOK_APPOINTMENT, result.getValue().orElseThrow().intent().getType());
    }

    // ===== Enhanced Format Tests =====

    @Test
    void parse_shouldParseEnhancedFormatWithAllFields() {
        metrics.reset();
        String jsonResponse = """
                {
                  "intent": "BOOK_APPOINTMENT",
                  "slots": {"customer_name": "Jan Kowalski"},
                  "confidence": 0.85,
                  "action": "create_booking",
                  "reply_text": "Rozumiem, że chce Pan umówić wizytę.",
                  "needs_clarification": ["service_type", "datetime"]
                }
                """;

        ChatResponse response = createChatResponse(jsonResponse);
        Result<NLUResult> result = parser.parse(response);

        assertTrue(result.isSuccess(), "Parse should succeed with enhanced format");
        NLUResult nlu = result.getValue().orElseThrow();
        assertEquals(IntentType.BOOK_APPOINTMENT, nlu.intent().getType());
        assertEquals("Jan Kowalski", nlu.extractedSlots().get("customer_name"));
        assertEquals(SuggestedAction.CREATE_BOOKING, nlu.suggestedAction());
        assertEquals("Rozumiem, że chce Pan umówić wizytę.", nlu.suggestedResponse());
        assertEquals(List.of("service_type", "datetime"), nlu.needsClarification());
        assertEquals(1, metrics.getStats().enhancedSuccess());
    }

    @Test
    void parse_shouldHandleEnhancedFormatWithNullOptionalFields() {
        String jsonResponse = """
                {
                  "intent": "GREETING",
                  "slots": {},
                  "confidence": 0.95,
                  "action": null,
                  "reply_text": "Dzień dobry!",
                  "needs_clarification": null
                }
                """;

        ChatResponse response = createChatResponse(jsonResponse);
        Result<NLUResult> result = parser.parse(response);

        assertTrue(result.isSuccess());
        NLUResult nlu = result.getValue().orElseThrow();
        assertEquals(SuggestedAction.NONE, nlu.suggestedAction());
        assertTrue(nlu.needsClarification().isEmpty());
    }

    @Test
    void parse_shouldHandleLegacyFormatThroughEnhancedParser() {
        metrics.reset();
        String jsonResponse = """
                {
                  "intent": "INFO_QUERY",
                  "extracted_slots": {"query_type": "hours"},
                  "confidence": 0.88,
                  "suggested_response": "Nasze godziny otwarcia..."
                }
                """;

        ChatResponse response = createChatResponse(jsonResponse);
        Result<NLUResult> result = parser.parse(response);

        assertTrue(result.isSuccess());
        NLUResult nlu = result.getValue().orElseThrow();
        assertEquals(IntentType.INFO_QUERY, nlu.intent().getType());
        assertEquals("hours", nlu.extractedSlots().get("query_type"));
        assertEquals(SuggestedAction.NONE, nlu.suggestedAction());
        assertTrue(nlu.needsClarification().isEmpty());
        // Legacy format is actually parsed by enhanced parser (backward compatible)
        assertEquals(1, metrics.getStats().enhancedSuccess());
    }

    @Test
    void parse_shouldHandlePartialExtractionWithRegex() {
        metrics.reset();
        // Malformed JSON but with extractable fields
        String partialJson = """
                Some text before
                { "intent": "GREETING", "confidence": 0.75, malformed field }
                Some text after
                """;

        ChatResponse response = createChatResponse(partialJson);
        Result<NLUResult> result = parser.parse(response);

        assertTrue(result.isSuccess(), "Parse should succeed with partial extraction");
        NLUResult nlu = result.getValue().orElseThrow();
        assertEquals(IntentType.GREETING, nlu.intent().getType());
        assertEquals(0.75, nlu.confidence().asDouble(), 0.001);
        assertEquals(1, metrics.getStats().partialSuccess());
    }

    @Test
    void parse_shouldHandleMalformedConfidenceInPartialExtraction() {
        metrics.reset();
        // Malformed JSON with a numeric-looking but unparseable confidence value.
        // The regex [0-9.]+ captures "1.2.3"; without the fix Double.parseDouble would throw
        // NumberFormatException and discard the already-extracted intent.
        String partialJson = """
                Some text before
                { "intent": "GREETING", "confidence": 1.2.3, malformed field }
                Some text after
                """;

        ChatResponse response = createChatResponse(partialJson);
        Result<NLUResult> result = parser.parse(response);

        assertTrue(result.isSuccess(), "Parse should succeed even with malformed confidence");
        NLUResult nlu = result.getValue().orElseThrow();
        assertEquals(IntentType.GREETING, nlu.intent().getType(),
                "Intent must be preserved despite confidence parse failure");
        assertEquals(0.3, nlu.confidence().asDouble(), 0.001,
                "Confidence should fall back to 0.3 safe default");
        assertEquals(1, metrics.getStats().partialSuccess());
    }

    @Test
    void parse_shouldUseFallbackForCompletelyMalformedResponse() {
        metrics.reset();
        String malformedResponse = "This is just plain text with no JSON at all";

        ChatResponse response = createChatResponse(malformedResponse);
        Result<NLUResult> result = parser.parse(response);

        assertTrue(result.isSuccess(), "Parse should succeed with fallback");
        NLUResult nlu = result.getValue().orElseThrow();
        assertEquals(IntentType.UNKNOWN, nlu.intent().getType());
        assertEquals(0.1, nlu.confidence().asDouble(), 0.001);
        assertEquals(SuggestedAction.TRANSFER_HUMAN, nlu.suggestedAction());
        assertFalse(nlu.suggestedResponse().isEmpty());
        assertEquals(List.of("user_intent"), nlu.needsClarification());
        assertEquals(1, metrics.getStats().fallbackUsed());
    }

    @Test
    void parse_shouldHandleAllSuggestedActionValues() {
        String[] actions = {"none", "check_availability", "create_booking",
            "update_booking", "cancel_booking", "lookup_faq", "transfer_human"};
        SuggestedAction[] expectedActions = {SuggestedAction.NONE, SuggestedAction.CHECK_AVAILABILITY,
            SuggestedAction.CREATE_BOOKING, SuggestedAction.UPDATE_BOOKING,
            SuggestedAction.CANCEL_BOOKING, SuggestedAction.LOOKUP_FAQ,
            SuggestedAction.TRANSFER_HUMAN};

        for (int i = 0; i < actions.length; i++) {
            String jsonResponse = String.format("""
                    {
                      "intent": "GREETING",
                      "slots": {},
                      "confidence": 0.9,
                      "action": "%s",
                      "reply_text": "Test",
                      "needs_clarification": []
                    }
                    """, actions[i]);

            ChatResponse response = createChatResponse(jsonResponse);
            Result<NLUResult> result = parser.parse(response);

            assertTrue(result.isSuccess());
            assertEquals(expectedActions[i], result.getValue().orElseThrow().suggestedAction(),
                "Action should match for: " + actions[i]);
        }
    }

    @Test
    void parse_shouldHandleMixedFieldNames() {
        // Enhanced format using old field names (backward compatibility)
        String jsonResponse = """
                {
                  "intent": "BOOK_APPOINTMENT",
                  "extracted_slots": {"customer_name": "Jan"},
                  "confidence": 0.85,
                  "action": "create_booking",
                  "suggested_response": "Old format response",
                  "needs_clarification": []
                }
                """;

        ChatResponse response = createChatResponse(jsonResponse);
        Result<NLUResult> result = parser.parse(response);

        assertTrue(result.isSuccess());
        NLUResult nlu = result.getValue().orElseThrow();
        assertEquals("Jan", nlu.extractedSlots().get("customer_name"));
        assertEquals("Old format response", nlu.suggestedResponse());
        assertEquals(SuggestedAction.CREATE_BOOKING, nlu.suggestedAction());
    }

    @Test
    void parse_shouldTrackMetricsCorrectly() {
        metrics.reset();

        // Parse enhanced format with new fields
        parse(createChatResponse("""
                {
                  "intent": "GREETING",
                  "slots": {},
                  "confidence": 0.9,
                  "action": "none",
                  "reply_text": "Test",
                  "needs_clarification": []
                }
                """));

        // Parse legacy format (also handled by enhanced parser due to backward compatibility)
        parse(createChatResponse("""
                {
                  "intent": "GREETING",
                  "extracted_slots": {},
                  "confidence": 0.9,
                  "suggested_response": "Test"
                }
                """));

        // Parse malformed (fallback)
        parse(createChatResponse("completely invalid"));

        var stats = metrics.getStats();
        assertEquals(3, stats.totalParses());
        // Both JSON formats are parsed by enhanced parser (backward compatible)
        assertEquals(2, stats.enhancedSuccess());
        assertEquals(0, stats.legacySuccess());
        assertEquals(1, stats.fallbackUsed());
    }

    private void parse(ChatResponse response) {
        parser.parse(response);
    }

    private ChatResponse createChatResponse(String content) {
        AssistantMessage message = new AssistantMessage(content);
        Generation generation = new Generation(message);
        return new ChatResponse(List.of(generation));
    }
}
