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
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Integration test for error recovery and auto-escalation.
 * <p>
 * Stage 10.1 - Phase 3: Error Recovery
 * <p>
 * Tests:
 * 1. Single errors are handled gracefully
 * 2. Multiple consecutive errors trigger auto-escalation
 * 3. TTS failures don't crash the pipeline
 * 4. LLM failures trigger graceful degradation
 */
@DisplayName("Error Recovery Integration Test")
class ErrorRecoveryIntegrationTest {

    private VoiceProcessingOrchestrator orchestrator;
    private ConversationApplicationService conversationService;
    private SpeechSynthesisService speechSynthesisService;
    private VoicePipelineProperties properties;
    private CallEscalationService callEscalationService;

    private UUID tenantId;
    private String streamSid;
    private Call testCall;
    private Conversation conversation;

    @BeforeEach
    void setUp() {
        // Initialize test data
        tenantId = UUID.randomUUID();
        streamSid = "MS-test-stream-sid";

        // Create test call first (it generates its own UUID)
        testCall = Call.initiate(
                tenantId,
                TwilioCallSid.of("CA12345678901234567890123456789012"),
                CallerId.of("+48123456789"),
                null,
                CallDirection.INBOUND
        );
        testCall.answer(); // Transition to IN_PROGRESS

        // Create test session using testCall's ID
        MediaStreamSession testSession = MediaStreamSession.start(testCall.getId(), streamSid, "CA-test-call-sid");

        // Mock dependencies
        CallRepository callRepository = mock(CallRepository.class);
        MediaStreamSessionRepository sessionRepository = mock(MediaStreamSessionRepository.class);
        conversationService = mock(ConversationApplicationService.class);
        speechSynthesisService = mock(SpeechSynthesisService.class);
        TwilioTTSFallbackService twilioTTSFallbackService = mock(TwilioTTSFallbackService.class);
        callEscalationService = mock(CallEscalationService.class);
        ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
        TwilioMarkTracker twilioMarkTracker = new TwilioMarkTracker();

        // Configure properties for fast error escalation
        properties = new VoicePipelineProperties(
                0.6,
                2000L,
                "Przepraszam, nie dosłyszałem. Czy możesz powtórzyć?",
                "Przepraszam, wystąpił problem z przetwarzaniem. Proszę poczekać, łączę z konsultantem.",
                true,
                true,
                "Hello",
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
                false,
                "Czy jesteś tam? Czy mogę jeszcze w czymś pomóc?",
                "Przepraszam, osiągnęliśmy maksymalny czas rozmowy. Czy mogę Cię połączyć z konsultantem?",
                "Nie otrzymuję odpowiedzi. Kończę połączenie. Dziękuję za kontakt.",
                1000,
                5,
                5000L,
                100
        );

        // Setup repository mocks - use testCall.getId()
        when(callRepository.findById(testCall.getId())).thenReturn(Optional.of(testCall));
        when(sessionRepository.findByStreamSid(streamSid)).thenReturn(Optional.of(testSession));

        // Setup conversation mock
        conversation = Conversation.start(tenantId, testCall.getCallerId());
        when(conversationService.startConversation(tenantId, testCall.getCallerId()))
                .thenReturn(conversation);

        // Setup escalation mock
        when(callEscalationService.executeEscalation(any(), any(), any()))
                .thenReturn(Result.success(null));

        // Setup Twilio TTS fallback mock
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
    @DisplayName("Single LLM error is handled gracefully without escalation")
    void testSingleLLMErrorRecovery() {
        // Given: Pipeline is initialized
        orchestrator.initializePipeline(streamSid, testCall.getId());

        // When: TTS succeeds
        when(speechSynthesisService.speak(anyString(), anyString()))
                .thenReturn(Result.success(null));

        // And: First LLM call fails
        when(conversationService.processUtteranceWithOrchestration(any(), any(), any()))
                .thenReturn(Result.failure("Temporary LLM error"));

        Result<ConversationResponse> result1 = orchestrator.processTranscript(
                streamSid,
                "Test utterance",
                0.95
        );

        // Then: Error is handled gracefully
        assertThat(result1.isSuccess()).isTrue();
        assertThat(result1.getValue()).isPresent();
        ConversationResponse response = result1.getValue().get();
        assertThat(response.action()).isEqualTo(ConversationAction.PROVIDE_INFORMATION);

        // And: No escalation yet (only 1 error)
        verify(callEscalationService, never()).executeEscalation(any(), any(), any());

        // When: Second call succeeds
        ConversationResponse successResponse = ConversationResponse.of(
                conversation.getId(),
                "Success response",
                ConversationAction.PROVIDE_INFORMATION,
                ConversationState.INFO_QUERY,
                false,
                new HashMap<>(),
                0.0
        );

        when(conversationService.processUtteranceWithOrchestration(any(), any(), any()))
                .thenReturn(Result.success(successResponse));

        Result<ConversationResponse> result2 = orchestrator.processTranscript(
                streamSid,
                "Another utterance",
                0.95
        );

        // Then: Success resets error counter
        assertThat(result2.isSuccess()).isTrue();

        assertThat(result2.getValue()).isPresent();
        assertThat(result2.getValue().get().action()).isEqualTo(ConversationAction.PROVIDE_INFORMATION);
    }

    @Test
    @DisplayName("Multiple consecutive low confidence transcripts trigger auto-escalation")
    void testAutoEscalationOnRepeatedLowConfidence() {
        // Given: Pipeline is initialized
        orchestrator.initializePipeline(streamSid, testCall.getId());

        when(speechSynthesisService.speak(anyString(), anyString()))
                .thenReturn(Result.success(null));

        // When: Process low confidence transcripts
        // Phase 4 degradation system: escalates on 3rd error (CRITICAL level)
        // First 2 errors send clarifications, 3rd triggers critical escalation
        orchestrator.processTranscript(streamSid, "unclear mumble 1", 0.3);
        orchestrator.processTranscript(streamSid, "unclear mumble 2", 0.3);

        // Then: Clarifications are sent for first 2 errors
        verify(speechSynthesisService, atLeast(2)).speak(
                eq(streamSid),
                contains("nie dosłyszałem")
        );

        // When: Third low confidence transcript (reaches CRITICAL level)
        orchestrator.processTranscript(streamSid, "unclear mumble 3", 0.2);

        // Then: Critical degradation escalation is triggered
        verify(callEscalationService).executeEscalation(
                eq(testCall.getId()),
                eq(tenantId),
                argThat(context ->
                    context.containsKey("reason") &&
                    ("auto_escalation".equals(context.get("reason")) || "critical_degradation".equals(context.get("reason")))
                )
        );
    }

    @Test
    @DisplayName("TTS failures don't crash the pipeline")
    void testTTSFailureRecovery() {
        // Given: Pipeline is initialized
        orchestrator.initializePipeline(streamSid, testCall.getId());

        // When: TTS fails
        when(speechSynthesisService.speak(anyString(), anyString()))
                .thenReturn(Result.failure("TTS service unavailable"));

        // And: LLM succeeds
        ConversationResponse response = ConversationResponse.of(
                conversation.getId(),
                "Response text",
                ConversationAction.PROVIDE_INFORMATION,
                ConversationState.INFO_QUERY,
                false,
                new HashMap<>(),
                0.0
        );

        when(conversationService.processUtteranceWithOrchestration(any(), any(), any()))
                .thenReturn(Result.success(response));

        Result<ConversationResponse> result = orchestrator.processTranscript(
                streamSid,
                "Test utterance",
                0.95
        );

        // Then: Pipeline continues despite TTS failure
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isPresent();
        assertThat(result.getValue().get().responseText()).isEqualTo("Response text");
    }

    @Test
    @DisplayName("Multiple consecutive TTS failures trigger auto-escalation")
    void testAutoEscalationOnRepeatedTTSFailure() {
        // Given: Pipeline is initialized
        orchestrator.initializePipeline(streamSid, testCall.getId());

        // When: TTS consistently fails
        when(speechSynthesisService.speak(anyString(), anyString()))
                .thenReturn(Result.failure("TTS service down"));

        // And: LLM succeeds
        ConversationResponse response = ConversationResponse.of(
                conversation.getId(),
                "Response text",
                ConversationAction.PROVIDE_INFORMATION,
                ConversationState.INFO_QUERY,
                false,
                new HashMap<>(),
                0.0
        );

        when(conversationService.processUtteranceWithOrchestration(any(), any(), any()))
                .thenReturn(Result.success(response));

        // When: Multiple transcripts are processed
        for (int i = 0; i <= properties.maxConsecutiveErrors(); i++) {
            orchestrator.processTranscript(
                    streamSid,
                    "Utterance " + i,
                    0.95
            );
        }

        // Then: Auto-escalation is triggered
        verify(callEscalationService).executeEscalation(
                eq(testCall.getId()),
                eq(tenantId),
                any()
        );
    }

    @Test
    @DisplayName("Mixed error types accumulate correctly")
    void testMixedErrorAccumulation() {
        // Given: Pipeline is initialized
        orchestrator.initializePipeline(streamSid, testCall.getId());

        when(speechSynthesisService.speak(anyString(), anyString()))
                .thenReturn(Result.success(null));

        // When: Mix of low confidence and LLM errors
        // Error 1: Low confidence
        orchestrator.processTranscript(streamSid, "mumble", 0.3);

        // Error 2: LLM failure
        when(conversationService.processUtteranceWithOrchestration(any(), any(), any()))
                .thenReturn(Result.failure("LLM error"));
        orchestrator.processTranscript(streamSid, "test", 0.95);

        // Error 3: Low confidence again
        orchestrator.processTranscript(streamSid, "unclear", 0.2);

        // Then: No escalation yet (different error types)
        verify(callEscalationService, never()).executeEscalation(any(), any(), any());

        // When: Another low confidence (consecutive threshold reached)
        orchestrator.processTranscript(streamSid, "more unclear", 0.25);
        orchestrator.processTranscript(streamSid, "still unclear", 0.28);

        // Then: Auto-escalation triggered
        verify(callEscalationService).executeEscalation(any(), any(), any());
    }

    @Test
    @DisplayName("Successful processing resets error counters")
    void testErrorCounterReset() {
        // Given: Pipeline is initialized
        orchestrator.initializePipeline(streamSid, testCall.getId());

        when(speechSynthesisService.speak(anyString(), anyString()))
                .thenReturn(Result.success(null));

        // When: Two errors occur
        orchestrator.processTranscript(streamSid, "unclear1", 0.3);
        orchestrator.processTranscript(streamSid, "unclear2", 0.25);

        // And: Then a successful processing
        ConversationResponse response = ConversationResponse.of(
                conversation.getId(),
                "Success",
                ConversationAction.PROVIDE_INFORMATION,
                ConversationState.INFO_QUERY,
                false,
                new HashMap<>(),
                0.0
        );

        when(conversationService.processUtteranceWithOrchestration(any(), any(), any()))
                .thenReturn(Result.success(response));

        orchestrator.processTranscript(streamSid, "clear utterance", 0.95);

        // And: Then more errors
        orchestrator.processTranscript(streamSid, "unclear3", 0.28);
        orchestrator.processTranscript(streamSid, "unclear4", 0.32);

        // Then: No escalation (counter was reset after success)
        verify(callEscalationService, never()).executeEscalation(any(), any(), any());
    }

    @Test
    @DisplayName("Initial greeting failure is handled gracefully")
    void testGreetingFailureRecovery() {
        // Given: Pipeline is initialized
        orchestrator.initializePipeline(streamSid, testCall.getId());

        // When: Greeting TTS fails
        when(speechSynthesisService.speak(eq(streamSid), anyString()))
                .thenReturn(Result.failure("TTS unavailable"));

        Result<Void> greetingResult = orchestrator.sendInitialGreeting(
                streamSid,
                tenantId,
                conversation.getId()
        );

        // Then: Failure is returned but pipeline can continue
        assertThat(greetingResult.isFailure()).isTrue();

        // And: Subsequent processing still works
        when(speechSynthesisService.speak(anyString(), anyString()))
                .thenReturn(Result.success(null));

        ConversationResponse response = ConversationResponse.of(
                conversation.getId(),
                "Response",
                ConversationAction.PROVIDE_INFORMATION,
                ConversationState.INFO_QUERY,
                false,
                new HashMap<>(),
                0.0
        );

        when(conversationService.processUtteranceWithOrchestration(any(), any(), any()))
                .thenReturn(Result.success(response));

        Result<ConversationResponse> result = orchestrator.processTranscript(
                streamSid,
                "test",
                0.95
        );

        assertThat(result.isSuccess()).isTrue();
    }
}
