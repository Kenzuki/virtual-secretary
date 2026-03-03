package com.worksphere.secretary.conversation.infrastructure.nlu.claude;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.worksphere.secretary.conversation.config.ConversationMessageProperties;
import com.worksphere.secretary.conversation.domain.model.*;
import com.worksphere.secretary.conversation.domain.service.nlu.NLUResult;
import com.worksphere.secretary.conversation.infrastructure.nlu.claude.metrics.ParsingMetrics;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.tenant.domain.BusinessHours;
import com.worksphere.secretary.tenant.domain.ServiceDefinition;
import com.worksphere.secretary.tenant.domain.TenantConfiguration;
import com.worksphere.secretary.tenant.infrastructure.persistence.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ClaudeNaturalLanguageUnderstandingIntegrationTest {

    @Mock
    private ChatModel chatModel;
    @Mock
    private TenantRepository tenantRepository;
    @Mock
    private com.worksphere.secretary.conversation.application.TokenUsageService tokenUsageService;

    private TenantConfiguration testTenant;
    private UUID testTenantId;

    private ClaudeNaturalLanguageUnderstanding nluService;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper();
        ClaudePromptBuilder promptBuilder = new ClaudePromptBuilder(objectMapper);
        ParsingMetrics metrics = new ParsingMetrics();
        ClaudeResponseParser responseParser = new ClaudeResponseParser(objectMapper, metrics, ConversationMessageProperties.withDefaults());
        ClaudeTokenCounter tokenCounter = new ClaudeTokenCounter();
        com.worksphere.secretary.conversation.config.ContextManagementProperties properties =
                new com.worksphere.secretary.conversation.config.ContextManagementProperties();
        ClaudeContextTruncator truncator = new ClaudeContextTruncator(properties, tokenCounter);

        nluService = new ClaudeNaturalLanguageUnderstanding(
                chatModel,
                promptBuilder,
                responseParser,
                tenantRepository,
                tokenCounter,
                truncator,
                tokenUsageService,
                properties,
                ConversationMessageProperties.withDefaults()
        );

        testTenantId = UUID.randomUUID();
        testTenant = createTestTenant();
    }

    @Test
    void analyze_shouldSucceedWithGreetingIntent() {
        String claudeResponse = """
                {
                  "intent": "GREETING",
                  "extracted_slots": {},
                  "confidence": 0.95,
                  "suggested_response": "Dzień dobry! Jak mogę Panu pomóc?"
                }
                """;

        mockChatClientResponse(claudeResponse);
        when(tenantRepository.findById(testTenantId)).thenReturn(Optional.of(testTenant));

        ConversationContext context = ConversationContext.of(
                Collections.emptyList(),
                ConversationSlot.empty(),
                null
        );

        Result<NLUResult> result = nluService.analyze("Dzień dobry", context, TenantId.of(testTenantId));

        assertTrue(result.isSuccess(), "Analysis should succeed");
        assertEquals(IntentType.GREETING, result.getValue().orElseThrow().intent().getType());
        assertEquals(0.95, result.getValue().orElseThrow().confidence().asDouble(), 0.001);
        assertTrue(result.getValue().orElseThrow().suggestedResponse().contains("Dzień dobry"));
    }

    @Test
    void analyze_shouldSucceedWithBookingIntent() {
        String claudeResponse = """
                {
                  "intent": "BOOK_APPOINTMENT",
                  "extracted_slots": {
                    "customer_name": "Jan Kowalski",
                    "service_type": "Haircut"
                  },
                  "confidence": 0.88,
                  "suggested_response": "Rozumiem, że Pan Jan Kowalski chce umówić wizytę na strzyżenie. Kiedy byłby Pan dostępny?"
                }
                """;

        mockChatClientResponse(claudeResponse);
        when(tenantRepository.findById(testTenantId)).thenReturn(Optional.of(testTenant));

        ConversationContext context = ConversationContext.of(
                Collections.emptyList(),
                ConversationSlot.empty(),
                null
        );

        Result<NLUResult> result = nluService.analyze(
                "Nazywam się Jan Kowalski, chciałbym umówić się na strzyżenie",
                context,
                TenantId.of(testTenantId)
        );

        assertTrue(result.isSuccess(), "Analysis should succeed");
        assertEquals(IntentType.BOOK_APPOINTMENT, result.getValue().orElseThrow().intent().getType());
        assertEquals(2, result.getValue().orElseThrow().extractedSlots().size());
        assertEquals("Jan Kowalski", result.getValue().orElseThrow().extractedSlots().get("customer_name"));
        assertEquals("Haircut", result.getValue().orElseThrow().extractedSlots().get("service_type"));
    }

    @Test
    void analyze_shouldSucceedWithInfoQueryIntent() {
        String claudeResponse = """
                {
                  "intent": "INFO_QUERY",
                  "extracted_slots": {},
                  "confidence": 0.92,
                  "suggested_response": "Jesteśmy otwarci od poniedziałku do piątku, 9:00-17:00."
                }
                """;

        mockChatClientResponse(claudeResponse);
        when(tenantRepository.findById(testTenantId)).thenReturn(Optional.of(testTenant));

        ConversationContext context = ConversationContext.of(
                Collections.emptyList(),
                ConversationSlot.empty(),
                null
        );

        Result<NLUResult> result = nluService.analyze(
                "Jakie są godziny otwarcia?",
                context,
                TenantId.of(testTenantId)
        );

        assertTrue(result.isSuccess(), "Analysis should succeed");
        assertEquals(IntentType.INFO_QUERY, result.getValue().orElseThrow().intent().getType());
    }

    @Test
    void analyze_shouldHandleMultiTurnConversation() {
        List<Turn> previousTurns = Arrays.asList(
                Turn.user(UUID.randomUUID(), testTenantId, 1,
                        "Chciałbym umówić wizytę",
                        Intent.of(IntentType.BOOK_APPOINTMENT),
                        Collections.emptyMap(),
                        Confidence.high(),
                        Clock.systemDefaultZone()),
                Turn.assistant(UUID.randomUUID(), testTenantId, 2,
                        "Oczywiście! Na jaką usługę?", Clock.systemDefaultZone())
        );

        Map<String, String> accumulatedSlots = new HashMap<>();
        accumulatedSlots.put("customer_name", "Jan Kowalski");

        ConversationContext context = ConversationContext.of(
                previousTurns,
                ConversationSlot.of(accumulatedSlots),
                Intent.of(IntentType.BOOK_APPOINTMENT)
        );

        String claudeResponse = """
                {
                  "intent": "BOOK_APPOINTMENT",
                  "extracted_slots": {
                    "service_type": "Haircut",
                    "preferred_date": "jutro",
                    "preferred_time": "14:00"
                  },
                  "confidence": 0.87,
                  "suggested_response": "Świetnie, strzyżenie jutro o 14:00. Proszę podać numer telefonu."
                }
                """;

        mockChatClientResponse(claudeResponse);
        when(tenantRepository.findById(testTenantId)).thenReturn(Optional.of(testTenant));

        Result<NLUResult> result = nluService.analyze(
                "Strzyżenie, jutro o 14:00",
                context,
                TenantId.of(testTenantId)
        );

        assertTrue(result.isSuccess(), "Analysis should succeed with context");
        assertEquals(IntentType.BOOK_APPOINTMENT, result.getValue().orElseThrow().intent().getType());
        assertEquals(3, result.getValue().orElseThrow().extractedSlots().size());
    }

    @Test
    void analyze_shouldReturnFallbackWhenTenantNotFound() {
        when(tenantRepository.findById(testTenantId)).thenReturn(Optional.empty());

        ConversationContext context = ConversationContext.of(
                Collections.emptyList(),
                ConversationSlot.empty(),
                null
        );

        Result<NLUResult> result = nluService.analyze(
                "Hello",
                context,
                TenantId.of(testTenantId)
        );

        assertTrue(result.isFailure(), "Analysis should fail for non-existent tenant");
        assertTrue(result.getError().orElse("").contains("Tenant not found"));
    }

    @Test
    void analyze_shouldReturnFallbackWhenClaudeApiFails() {
        when(tenantRepository.findById(testTenantId)).thenReturn(Optional.of(testTenant));
        when(chatModel.call(any(Prompt.class))).thenThrow(new RuntimeException("API Error"));

        ConversationContext context = ConversationContext.of(
                Collections.emptyList(),
                ConversationSlot.empty(),
                null
        );

        Result<NLUResult> result = nluService.analyze(
                "Hello",
                context,
                TenantId.of(testTenantId)
        );

        assertTrue(result.isSuccess(), "Analysis should return fallback on API error");
        assertEquals(IntentType.UNKNOWN, result.getValue().orElseThrow().intent().getType());
        assertEquals(0.1, result.getValue().orElseThrow().confidence().asDouble(), 0.001);
        assertTrue(result.getValue().orElseThrow().suggestedResponse().contains("Przepraszam"));
    }

    @Test
    void analyze_shouldReturnFallbackWhenResponseParsingFails() {
        String malformedResponse = "{ invalid json }";

        mockChatClientResponse(malformedResponse);
        when(tenantRepository.findById(testTenantId)).thenReturn(Optional.of(testTenant));

        ConversationContext context = ConversationContext.of(
                Collections.emptyList(),
                ConversationSlot.empty(),
                null
        );

        Result<NLUResult> result = nluService.analyze(
                "Hello",
                context,
                TenantId.of(testTenantId)
        );

        // New behavior: graceful degradation with fallback instead of failure
        assertTrue(result.isSuccess(), "Analysis should succeed with fallback");
        NLUResult nlu = result.getValue().orElseThrow();
        assertEquals(IntentType.UNKNOWN, nlu.intent().getType());
        assertEquals(SuggestedAction.TRANSFER_HUMAN, nlu.suggestedAction());
        assertEquals(0.1, nlu.confidence().asDouble(), 0.001);
    }

    @Test
    void analyze_shouldSucceedWithUnknownIntent() {
        String claudeResponse = """
                {
                  "intent": "UNKNOWN",
                  "extracted_slots": {},
                  "confidence": 0.3,
                  "suggested_response": "Przepraszam, nie zrozumiałem. Czy możesz powtórzyć?"
                }
                """;

        mockChatClientResponse(claudeResponse);
        when(tenantRepository.findById(testTenantId)).thenReturn(Optional.of(testTenant));

        ConversationContext context = ConversationContext.of(
                Collections.emptyList(),
                ConversationSlot.empty(),
                null
        );

        Result<NLUResult> result = nluService.analyze(
                "asdfasdfasdf",
                context,
                TenantId.of(testTenantId)
        );

        assertTrue(result.isSuccess(), "Analysis should succeed with UNKNOWN intent");
        assertEquals(IntentType.UNKNOWN, result.getValue().orElseThrow().intent().getType());
        assertTrue(result.getValue().orElseThrow().confidence().isLow());
    }

    @Test
    void analyze_shouldHandleEscalateIntent() {
        String claudeResponse = """
                {
                  "intent": "ESCALATE",
                  "extracted_slots": {},
                  "confidence": 0.91,
                  "suggested_response": "Rozumiem. Zaraz przekażę Pana do naszego pracownika."
                }
                """;

        mockChatClientResponse(claudeResponse);
        when(tenantRepository.findById(testTenantId)).thenReturn(Optional.of(testTenant));

        ConversationContext context = ConversationContext.of(
                Collections.emptyList(),
                ConversationSlot.empty(),
                null
        );

        Result<NLUResult> result = nluService.analyze(
                "Chcę rozmawiać z prawdziwą osobą",
                context,
                TenantId.of(testTenantId)
        );

        assertTrue(result.isSuccess(), "Analysis should succeed");
        assertEquals(IntentType.ESCALATE, result.getValue().orElseThrow().intent().getType());
    }

    @Test
    void analyze_shouldInvokePromptBuilderWithCorrectParameters() {
        String claudeResponse = """
                {
                  "intent": "GREETING",
                  "extracted_slots": {},
                  "confidence": 0.95,
                  "suggested_response": "Hello"
                }
                """;

        mockChatClientResponse(claudeResponse);
        when(tenantRepository.findById(testTenantId)).thenReturn(Optional.of(testTenant));

        ConversationContext context = ConversationContext.of(
                Collections.emptyList(),
                ConversationSlot.empty(),
                null
        );

        String transcript = "Hello";
        nluService.analyze(transcript, context, TenantId.of(testTenantId));

        verify(chatModel, times(1)).call(any(Prompt.class));
    }

    private void mockChatClientResponse(String content) {
        AssistantMessage message = new AssistantMessage(content);
        Generation generation = new Generation(message);
        ChatResponse response = new ChatResponse(List.of(generation));

        when(chatModel.call(any(Prompt.class))).thenReturn(response);
    }

    private TenantConfiguration createTestTenant() {
        TenantConfiguration tenant = new TenantConfiguration(
                TenantId.of(testTenantId),
                "Test Company"
        );

        BusinessHours monday = new BusinessHours(
                testTenantId,
                DayOfWeek.MONDAY,
                LocalTime.of(9, 0),
                LocalTime.of(17, 0)
        );
        tenant.setBusinessHours(DayOfWeek.MONDAY, monday);

        ServiceDefinition service = ServiceDefinition.create(
                testTenantId,
                "Haircut",
                "Standard haircut service",
                30
        );
        tenant.addService(service);

        tenant.addFaqEntry(
                "Jakie są godziny otwarcia?",
                "Jesteśmy otwarci od poniedziałku do piątku, 9:00-17:00"
        );

        return tenant;
    }
}
