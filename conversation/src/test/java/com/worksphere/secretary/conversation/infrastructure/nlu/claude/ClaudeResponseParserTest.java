package com.worksphere.secretary.conversation.infrastructure.nlu.claude;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.worksphere.secretary.conversation.domain.model.IntentType;
import com.worksphere.secretary.conversation.domain.service.nlu.NLUResult;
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

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        parser = new ClaudeResponseParser(objectMapper);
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
    void parse_shouldFailWithMalformedJson() {
        String malformedJson = "{ invalid json }";

        ChatResponse response = createChatResponse(malformedJson);
        Result<NLUResult> result = parser.parse(response);

        assertTrue(result.isFailure(), "Parse should fail with malformed JSON");
        assertTrue(result.getError().orElse("").contains("Failed to parse Claude response"));
    }

    @Test
    void parse_shouldFailWithNullResponse() {
        Result<NLUResult> result = parser.parse(null);

        assertTrue(result.isFailure(), "Parse should fail with null response");
    }

    @Test
    void parse_shouldFailWithEmptyContent() {
        ChatResponse response = createChatResponse("");
        Result<NLUResult> result = parser.parse(response);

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

    private ChatResponse createChatResponse(String content) {
        AssistantMessage message = new AssistantMessage(content);
        Generation generation = new Generation(message);
        return new ChatResponse(List.of(generation));
    }
}
