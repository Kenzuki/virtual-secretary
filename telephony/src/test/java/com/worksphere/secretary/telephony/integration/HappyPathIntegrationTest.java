package com.worksphere.secretary.telephony.integration;

import com.worksphere.secretary.conversation.application.ConversationApplicationService;
import com.worksphere.secretary.conversation.application.dto.ConversationResponse;
import com.worksphere.secretary.conversation.domain.model.*;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.application.*;
import com.worksphere.secretary.telephony.domain.model.Call;
import org.springframework.context.ApplicationEventPublisher;
import com.worksphere.secretary.telephony.domain.model.CallDirection;
import com.worksphere.secretary.telephony.domain.model.MediaStreamSession;
import com.worksphere.secretary.telephony.domain.model.TwilioCallSid;
import com.worksphere.secretary.telephony.repository.CallRepository;
import com.worksphere.secretary.telephony.repository.MediaStreamSessionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

/**
 * Integration test for the complete happy path call flow.
 * <p>
 * Stage 10.1: End-to-End Call Flow Integration
 * <p>
 * Tests the complete flow:
 * 1. Pipeline initialization
 * 2. Initial greeting sent
 * 3. Conversation processing (user utterance → LLM → response)
 * 4. Goodbye flow with proper TTS completion
 */
@DisplayName("Happy Path Integration Test - Complete Call Flow")
class HappyPathIntegrationTest {

    private VoiceProcessingOrchestrator orchestrator;
    private ConversationApplicationService conversationService;
    private SpeechSynthesisService speechSynthesisService;
    private VoicePipelineProperties properties;
    private CallEscalationService callEscalationService;

    private UUID tenantId;
    private UUID callId;
    private String streamSid;
    private Call testCall;

    @BeforeEach
    void setUp() {
        // Initialize test data
        tenantId = UUID.randomUUID();
        callId = UUID.randomUUID();
        streamSid = "MS-test-stream-sid";

        // Create test call
        testCall = Call.initiate(
                tenantId,
                TwilioCallSid.of("CA12345678901234567890123456789012"),
                CallerId.of("+48123456789"),
                null,
                CallDirection.INBOUND
        );
        testCall.answer(); // Transition to IN_PROGRESS

        // Mock dependencies
        CallRepository callRepository = mock(CallRepository.class);
        MediaStreamSessionRepository sessionRepository = mock(MediaStreamSessionRepository.class);
        conversationService = mock(ConversationApplicationService.class);
        speechSynthesisService = mock(SpeechSynthesisService.class);
        TwilioTTSFallbackService twilioTTSFallbackService = mock(TwilioTTSFallbackService.class);
        callEscalationService = mock(CallEscalationService.class);
        ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
        TwilioMarkTracker twilioMarkTracker = new TwilioMarkTracker();

        // Configure properties
        properties = new VoicePipelineProperties(
                0.6,
                2000L,
                "Przepraszam, nie dosłyszałem. Czy możesz powtórzyć?",
                "Przepraszam, wystąpił problem z przetwarzaniem. Proszę poczekać, łączę z konsultantem.",
                true,
                true,
                "Witam w wirtualnym sekretariacie. W czym mogę pomóc?",
                false,
                "Dziękuję za rozmowę. Do widzenia!",
                100L,
                3,
                true,
                true,
                300L,
                30L,
                15L,
                "Przepraszam za problemy techniczne. Czy chciałbyś porozmawiać z naszym konsultantem?",
                "Przepraszam, mamy poważne problemy techniczne. Łączę Cię z naszym konsultantem.",
                true,
                "Czy jesteś tam? Czy mogę jeszcze w czymś pomóc?",
                "Przepraszam, osiągnęliśmy maksymalny czas rozmowy. Czy mogę Cię połączyć z konsultantem?",
                "Nie otrzymuję odpowiedzi. Kończę połączenie. Dziękuję za kontakt.",
                1000,
                5,
                5000L,
                100
        );

        // Setup repository mocks
        when(callRepository.findById(callId)).thenReturn(Optional.of(testCall));
        when(callRepository.save(any(Call.class))).thenAnswer(inv -> inv.getArgument(0));

        // Setup session repository mock
        MediaStreamSession testSession = MediaStreamSession.start(callId, streamSid, "CA12345678901234567890123456789012");
        when(sessionRepository.findByStreamSid(streamSid)).thenReturn(Optional.of(testSession));

        // Setup TTS mocks - always succeed
        when(speechSynthesisService.speak(anyString(), anyString()))
                .thenReturn(Result.success(null));
        when(twilioTTSFallbackService.speak(anyString(), anyString()))
                .thenReturn(Result.success(null));
        when(twilioTTSFallbackService.isAvailable(anyString()))
                .thenReturn(true);

        // Create orchestrator
        StreamContextRegistry registry = new StreamContextRegistry();
        orchestrator = new VoiceProcessingOrchestrator(
                conversationService,
                speechSynthesisService,
                twilioTTSFallbackService,
                callRepository,
                sessionRepository,
                properties,
                callEscalationService,
                eventPublisher,
                twilioMarkTracker,
                registry
        );
    }

    @Test
    @DisplayName("Complete call flow: greeting → info query → goodbye")
    void testCompleteCallFlow() {
        // Given: A new conversation starts
        Conversation conversation = Conversation.start(tenantId, testCall.getCallerId());
        when(conversationService.startConversation(tenantId, testCall.getCallerId()))
                .thenReturn(conversation);

        // When: Pipeline is initialized
        Result<Conversation> initResult = orchestrator.initializePipeline(streamSid, callId);

        // Then: Pipeline initialization succeeds
        assertThat(initResult.isSuccess()).isTrue();
        assertThat(initResult.getValue()).isPresent();

        // When: Initial greeting is sent
        Result<Void> greetingResult = orchestrator.sendInitialGreeting(
                streamSid,
                tenantId,
                conversation.getId()
        );

        // Then: Greeting is sent via TTS
        assertThat(greetingResult.isSuccess()).isTrue();
        verify(speechSynthesisService).speak(
                eq(streamSid),
                eq(properties.defaultGreetingMessage())
        );

        // Given: User asks "What are your hours?"
        String userUtterance = "What are your hours?";
        ConversationResponse infoResponse = ConversationResponse.of(
                conversation.getId(),
                "We are open Monday to Friday, 9 AM to 5 PM.",
                ConversationAction.PROVIDE_INFORMATION,
                ConversationState.INFO_QUERY,
                false,
                new HashMap<>(),
                0.0
        );

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId),
                eq(conversation.getId()),
                eq(userUtterance)
        )).thenReturn(Result.success(infoResponse));

        // When: User utterance is processed
        Result<ConversationResponse> processResult = orchestrator.processTranscript(
                streamSid,
                userUtterance,
                0.95 // High confidence
        );

        // Then: Response is processed and sent via TTS
        assertThat(processResult.isSuccess()).isTrue();
        assertThat(processResult.getValue()).isPresent();
        ConversationResponse response = processResult.getValue().get();
        assertThat(response.responseText()).isEqualTo("We are open Monday to Friday, 9 AM to 5 PM.");
        verify(speechSynthesisService).speak(
                eq(streamSid),
                eq("We are open Monday to Friday, 9 AM to 5 PM.")
        );

        // Given: User says goodbye
        String goodbyeUtterance = "Thank you, goodbye!";
        ConversationResponse goodbyeResponse = ConversationResponse.of(
                conversation.getId(),
                "Dziękuję za rozmowę. Do widzenia!",
                ConversationAction.END_CONVERSATION,
                ConversationState.GOODBYE,
                false,
                new HashMap<>(),
                0.0
        );

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId),
                eq(conversation.getId()),
                eq(goodbyeUtterance)
        )).thenReturn(Result.success(goodbyeResponse));

        // When: Goodbye utterance is processed
        Result<ConversationResponse> goodbyeResult = orchestrator.processTranscript(
                streamSid,
                goodbyeUtterance,
                0.98
        );

        // Then: Goodbye is handled with TTS completion wait
        assertThat(goodbyeResult.isSuccess()).isTrue();
        assertThat(goodbyeResult.getValue()).isPresent();
        ConversationResponse finalResponse = goodbyeResult.getValue().get();
        assertThat(finalResponse.currentState()).isEqualTo(ConversationState.GOODBYE);
        verify(speechSynthesisService).speak(
                eq(streamSid),
                eq("Dziękuję za rozmowę. Do widzenia!")
        );

        // When: Pipeline is finalized
        orchestrator.finalizePipeline(streamSid);

        // Then: Conversation mapping is cleaned up
        assertThat(orchestrator.getConversationId(streamSid)).isEmpty();
    }

    @Test
    @DisplayName("Low confidence triggers clarification without escalation")
    void testLowConfidenceHandling() {
        // Given: Pipeline is initialized
        Conversation conversation = Conversation.start(tenantId, testCall.getCallerId());
        when(conversationService.startConversation(tenantId, testCall.getCallerId()))
                .thenReturn(conversation);

        orchestrator.initializePipeline(streamSid, callId);

        // When: Low confidence transcript is received
        Result<ConversationResponse> result = orchestrator.processTranscript(
                streamSid,
                "mumble mumble unclear",
                0.3 // Below threshold
        );

        // Then: Clarification is requested
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isPresent();
        ConversationResponse response = result.getValue().get();
        assertThat(response.action()).isEqualTo(ConversationAction.REQUEST_CLARIFICATION);
        verify(speechSynthesisService).speak(
                eq(streamSid),
                contains("nie dosłyszałem")
        );
    }

    @Test
    @DisplayName("Successful conversation without errors - no escalation")
    void testNoErrorsNoEscalation() {
        // Given: Pipeline is initialized
        Conversation conversation = Conversation.start(tenantId, testCall.getCallerId());
        when(conversationService.startConversation(tenantId, testCall.getCallerId()))
                .thenReturn(conversation);

        orchestrator.initializePipeline(streamSid, callId);

        // When: Multiple successful interactions occur
        for (int i = 0; i < 5; i++) {
            ConversationResponse response = ConversationResponse.of(
                    conversation.getId(),
                    "Response " + i,
                    ConversationAction.PROVIDE_INFORMATION,
                    ConversationState.INFO_QUERY,
                    false,
                    new HashMap<>(),
                    0.0
            );

            when(conversationService.processUtteranceWithOrchestration(
                    eq(tenantId),
                    eq(conversation.getId()),
                    anyString()
            )).thenReturn(Result.success(response));

            when(speechSynthesisService.speak(anyString(), anyString()))
                    .thenReturn(Result.success(null));

            Result<ConversationResponse> result = orchestrator.processTranscript(
                    streamSid,
                    "Utterance " + i,
                    0.9
            );

            assertThat(result.isSuccess()).isTrue();
        }

        // Then: No escalation should have occurred
        verify(callEscalationService, never()).executeEscalation(any(), any(), any());
    }

    @Test
    @DisplayName("Pipeline metrics are tracked correctly")
    void testMetricsTracking() {
        // Given: Pipeline is initialized
        Conversation conversation = Conversation.start(tenantId, testCall.getCallerId());
        when(conversationService.startConversation(tenantId, testCall.getCallerId()))
                .thenReturn(conversation);

        orchestrator.initializePipeline(streamSid, callId);

        // When: A transcript is processed
        ConversationResponse response = ConversationResponse.of(
                conversation.getId(),
                "Test response",
                ConversationAction.PROVIDE_INFORMATION,
                ConversationState.INFO_QUERY,
                false,
                new HashMap<>(),
                0.0
        );

        when(conversationService.processUtteranceWithOrchestration(any(), any(), any()))
                .thenReturn(Result.success(response));

        orchestrator.processTranscript(streamSid, "Test utterance", 0.95);

        // Then: Metrics should be available
        Optional<VoiceProcessingMetrics> metrics = orchestrator.getMetrics(streamSid);
        assertThat(metrics).isPresent();
    }
}
