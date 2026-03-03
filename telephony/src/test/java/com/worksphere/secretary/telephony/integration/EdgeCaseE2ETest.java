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
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Edge Case End-to-End Tests
 * <p>
 * Stage 10.1 - Phase 6: Complete E2E Testing - Edge Cases
 * <p>
 * Tests unusual, boundary, and stress scenarios:
 * - Very long conversations (near timeout limits)
 * - Very short conversations (single turn)
 * - Rapid user responses (stress test)
 * - Multiple service failures simultaneously
 * - Boundary conditions (thresholds, limits)
 * - Recovery from extreme degradation
 */
@DisplayName("Edge Case E2E Test")
class EdgeCaseE2ETest {

    private VoiceProcessingOrchestrator orchestrator;
    private CallTimeoutHandler callTimeoutHandler;
    private ConversationApplicationService conversationService;
    private SpeechSynthesisService speechSynthesisService;
    private TwilioTTSFallbackService twilioTTSFallbackService;
    private CallRepository callRepository;
    private MediaStreamSessionRepository sessionRepository;
    private VoicePipelineProperties properties;
    private CallEscalationService callEscalationService;
    private ApplicationEventPublisher eventPublisher;
    private TwilioMarkTracker twilioMarkTracker;

    private UUID tenantId;
    private String streamSid;
    private Call testCall;
    private Conversation conversation;

    @BeforeEach
    void setUp() {
        // Initialize test data
        tenantId = UUID.randomUUID();
        streamSid = "MS-edge-case-test";

        // Create test call
        testCall = Call.initiate(
                tenantId,
                TwilioCallSid.of("CA12345678901234567890123456789012"),
                CallerId.of("+48123456789"),
                null,
                CallDirection.INBOUND
        );
        testCall.answer();

        // Create conversation
        conversation = Conversation.start(tenantId, testCall.getCallerId());

        // Create test session
        MediaStreamSession testSession = MediaStreamSession.start(testCall.getId(), streamSid, "CA12345678901234567890123456789012");

        // Mock dependencies
        callRepository = mock(CallRepository.class);
        sessionRepository = mock(MediaStreamSessionRepository.class);
        conversationService = mock(ConversationApplicationService.class);
        speechSynthesisService = mock(SpeechSynthesisService.class);
        twilioTTSFallbackService = mock(TwilioTTSFallbackService.class);
        callEscalationService = mock(CallEscalationService.class);
        eventPublisher = mock(ApplicationEventPublisher.class);
        twilioMarkTracker = new TwilioMarkTracker();

        // Configure properties with default values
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
        when(callRepository.findById(testCall.getId())).thenReturn(Optional.of(testCall));
        when(callRepository.save(any(Call.class))).thenAnswer(inv -> inv.getArgument(0));
        when(sessionRepository.findByStreamSid(streamSid)).thenReturn(Optional.of(testSession));

        // Setup TTS mocks - succeed by default
        when(speechSynthesisService.speak(anyString(), anyString()))
                .thenReturn(Result.success(null));
        when(twilioTTSFallbackService.speak(anyString(), anyString()))
                .thenReturn(Result.success(null));
        when(twilioTTSFallbackService.isAvailable(anyString()))
                .thenReturn(true);

        // Setup conversation service
        when(conversationService.startConversation(tenantId, testCall.getCallerId()))
                .thenReturn(conversation);
        when(callEscalationService.executeEscalation(any(), any(), any()))
                .thenReturn(Result.success(null));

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
        callTimeoutHandler = new CallTimeoutHandler(
                registry,
                speechSynthesisService,
                twilioTTSFallbackService,
                properties,
                eventPublisher,
                twilioMarkTracker
        );
    }

    @Test
    @DisplayName("Edge Case: Very short conversation - immediate goodbye")
    void shouldHandleVeryShortConversationWithImmediateGoodbye() {
        // Initialize
        orchestrator.initializePipeline(streamSid, testCall.getId());
        orchestrator.sendInitialGreeting(streamSid, tenantId, conversation.getId());

        // User immediately says goodbye
        String utterance = "Sorry, wrong number. Goodbye!";
        ConversationResponse response = ConversationResponse.of(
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
                eq(utterance)
        )).thenReturn(Result.success(response));

        Result<ConversationResponse> result = orchestrator.processTranscript(
                streamSid,
                utterance,
                0.95
        );

        // Verify conversation ended gracefully
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isPresent();
        assertThat(result.getValue().get().currentState()).isEqualTo(ConversationState.GOODBYE);

        orchestrator.finalizePipeline(streamSid);

        // Verify: greeting + goodbye = 2 TTS calls
        verify(speechSynthesisService, times(2)).speak(anyString(), anyString());
        verify(callEscalationService, never()).executeEscalation(any(), any(), any());
    }

    @Test
    @DisplayName("Edge Case: Very long conversation near timeout threshold")
    void shouldHandleVeryLongConversationNearTimeoutThreshold() throws InterruptedException {
        // Configure short timeout for testing (6 seconds)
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
                6L,
                30L,
                15L,
                "Przepraszam za problemy techniczne. Czy chciałbyś porozmawiać z naszym konsultantem?",
                "Przepraszam, mamy poważne problemy techniczne. Łączę Cię z naszym konsultantem.",
                true,
                "Czy jesteś tam? Czy mogę jeszcze w czymś pomóc?",
                "Osiągnęliśmy maksymalny czas rozmowy. Czy mogę Cię połączyć?",
                "Nie otrzymuję odpowiedzi. Kończę połączenie. Dziękuję za kontakt.",
                1000,
                5,
                5000L,
                100
        );

        // Recreate orchestrator with new properties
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
                new StreamContextRegistry()
        );

        // Initialize
        orchestrator.initializePipeline(streamSid, testCall.getId());
        orchestrator.sendInitialGreeting(streamSid, tenantId, conversation.getId());

        // Simulate multiple utterances over time
        for (int i = 1; i <= 3; i++) {
            String utterance = "Question number " + i;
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
                    eq(utterance)
            )).thenReturn(Result.success(response));

            orchestrator.processTranscript(streamSid, utterance, 0.90);

            // Wait to accumulate time
            Thread.sleep(2100); // 2.1s per turn = 6.3s total
        }

        // Next utterance should trigger timeout
        String utterance4 = "One more question";
        ConversationResponse response4 = ConversationResponse.of(
                conversation.getId(),
                "Response 4",
                ConversationAction.PROVIDE_INFORMATION,
                ConversationState.INFO_QUERY,
                false,
                new HashMap<>(),
                0.0
        );

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId),
                eq(conversation.getId()),
                eq(utterance4)
        )).thenReturn(Result.success(response4));

        Result<ConversationResponse> result4 = orchestrator.processTranscript(
                streamSid,
                utterance4,
                0.90
        );

        // Verify timeout was detected and escalation triggered
        assertThat(result4.isSuccess()).isTrue();
        verify(callEscalationService).executeEscalation(
                eq(testCall.getId()),
                eq(tenantId),
                argThat(context -> "conversation_timeout".equals(context.get("reason")))
        );

        orchestrator.finalizePipeline(streamSid);
    }

    @Test
    @DisplayName("Edge Case: Rapid consecutive user responses")
    void shouldHandleRapidConsecutiveUserResponses() {
        // Initialize
        orchestrator.initializePipeline(streamSid, testCall.getId());
        orchestrator.sendInitialGreeting(streamSid, tenantId, conversation.getId());

        // Simulate 10 rapid-fire responses (stress test)
        for (int i = 1; i <= 10; i++) {
            String utterance = "Rapid message " + i;
            ConversationResponse response = ConversationResponse.of(
                    conversation.getId(),
                    "Quick response " + i,
                    ConversationAction.PROVIDE_INFORMATION,
                    ConversationState.INFO_QUERY,
                    false,
                    new HashMap<>(),
                    0.0
            );

            when(conversationService.processUtteranceWithOrchestration(
                    eq(tenantId),
                    eq(conversation.getId()),
                    eq(utterance)
            )).thenReturn(Result.success(response));

            Result<ConversationResponse> result = orchestrator.processTranscript(
                    streamSid,
                    utterance,
                    0.90
            );

            assertThat(result.isSuccess()).isTrue();
        }

        // Verify all processed without errors
        Optional<VoiceProcessingMetrics> metrics = orchestrator.getMetrics(streamSid);
        assertThat(metrics).isPresent();
        assertThat(metrics.get().getPipelineCompletedCount()).isEqualTo(10);

        // No escalation should occur from rapid responses
        verify(callEscalationService, never()).executeEscalation(any(), any(), any());

        orchestrator.finalizePipeline(streamSid);
    }

    @Test
    @DisplayName("Edge Case: All services fail simultaneously")
    void shouldHandleAllServicesFailingSimultaneously() {
        // Configure all services to fail
        reset(speechSynthesisService, twilioTTSFallbackService, conversationService);

        when(speechSynthesisService.speak(anyString(), anyString()))
                .thenReturn(Result.failure("ElevenLabs service down"));
        when(twilioTTSFallbackService.speak(anyString(), anyString()))
                .thenReturn(Result.failure("Twilio TTS service down"));
        when(twilioTTSFallbackService.isAvailable(anyString()))
                .thenReturn(false);
        when(conversationService.startConversation(any(), any()))
                .thenReturn(conversation);
        when(conversationService.processUtteranceWithOrchestration(any(), any(), any()))
                .thenReturn(Result.failure("LLM service unavailable"));

        // Initialize - greeting will fail
        orchestrator.initializePipeline(streamSid, testCall.getId());
        Result<Void> greetingResult = orchestrator.sendInitialGreeting(
                streamSid,
                tenantId,
                conversation.getId()
        );

        // Greeting failure should be handled gracefully
        assertThat(greetingResult.isFailure()).isTrue();

        // Process 3 utterances - all will fail but return graceful error responses
        for (int i = 1; i <= 3; i++) {
            Result<ConversationResponse> result = orchestrator.processTranscript(
                    streamSid,
                    "User utterance " + i,
                    0.90
            );

            // LLM failures should be handled gracefully
            assertThat(result.isSuccess()).isTrue();
            if (result.getValue().isPresent()) {
                // Non-critical errors: error message delivered as PROVIDE_INFORMATION (conversation stays live)
                // Critical-degradation threshold reached: ESCALATE (real escalation triggered)
                assertThat(result.getValue().get().action()).isIn(
                        ConversationAction.PROVIDE_INFORMATION,
                        ConversationAction.ESCALATE
                );
            }
        }

        // After 3 LLM errors, critical degradation escalation should trigger
        verify(callEscalationService).executeEscalation(
                eq(testCall.getId()),
                eq(tenantId),
                argThat(context -> {
                    String reason = (String) context.get("reason");
                    // Can be either auto_escalation or critical_degradation depending on degradation level
                    return reason != null && (reason.contains("auto_escalation") || reason.contains("critical_degradation"));
                })
        );

        orchestrator.finalizePipeline(streamSid);
    }

    @Test
    @DisplayName("Edge Case: Exact threshold boundary - 3rd error triggers escalation")
    void shouldEscalateOnThirdConsecutiveError() {
        // Configure LLM to fail exactly 3 times
        reset(conversationService);
        when(conversationService.startConversation(any(), any()))
                .thenReturn(conversation);
        when(conversationService.processUtteranceWithOrchestration(any(), any(), any()))
                .thenReturn(Result.failure("LLM error"))
                .thenReturn(Result.failure("LLM error"))
                .thenReturn(Result.failure("LLM error"));

        // Initialize
        orchestrator.initializePipeline(streamSid, testCall.getId());
        orchestrator.sendInitialGreeting(streamSid, tenantId, conversation.getId());

        // First error - no escalation
        orchestrator.processTranscript(streamSid, "Utterance 1", 0.90);
        verify(callEscalationService, never()).executeEscalation(any(), any(), any());

        // Second error - no escalation
        orchestrator.processTranscript(streamSid, "Utterance 2", 0.90);
        verify(callEscalationService, never()).executeEscalation(any(), any(), any());

        // Third error - should trigger escalation
        orchestrator.processTranscript(streamSid, "Utterance 3", 0.90);
        verify(callEscalationService).executeEscalation(any(), any(), any());

        orchestrator.finalizePipeline(streamSid);
    }

    @Test
    @DisplayName("Edge Case: Recovery at threshold - error then success")
    void shouldRecoverAfterErrorAtThreshold() {
        // Configure LLM: fail 2 times, then succeed
        reset(conversationService);
        when(conversationService.startConversation(any(), any()))
                .thenReturn(conversation);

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
                .thenReturn(Result.failure("LLM error"))
                .thenReturn(Result.failure("LLM error"))
                .thenReturn(Result.success(successResponse)); // 3rd attempt succeeds

        // Initialize
        orchestrator.initializePipeline(streamSid, testCall.getId());
        orchestrator.sendInitialGreeting(streamSid, tenantId, conversation.getId());

        // First two failures
        orchestrator.processTranscript(streamSid, "Utterance 1", 0.90);
        orchestrator.processTranscript(streamSid, "Utterance 2", 0.90);

        // Third succeeds - should NOT escalate
        Result<ConversationResponse> result3 = orchestrator.processTranscript(
                streamSid,
                "Utterance 3",
                0.90
        );

        assertThat(result3.isSuccess()).isTrue();
        verify(callEscalationService, never()).executeEscalation(any(), any(), any());

        // Error counter should be reset after success
        // Next error should start from 1, not 3
        when(conversationService.processUtteranceWithOrchestration(any(), any(), any()))
                .thenReturn(Result.failure("LLM error"));

        orchestrator.processTranscript(streamSid, "Utterance 4", 0.90);
        verify(callEscalationService, never()).executeEscalation(any(), any(), any());

        orchestrator.finalizePipeline(streamSid);
    }

    @Test
    @DisplayName("Edge Case: Extended silence during active conversation")
    void shouldHandleExtendedSilenceDuringActiveConversation() throws InterruptedException {
        // Configure short silence timeouts for testing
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
                2L,
                3L,
                "Przepraszam za problemy techniczne. Czy chciałbyś porozmawiać z naszym konsultantem?",
                "Przepraszam, mamy poważne problemy techniczne. Łączę Cię z naszym konsultantem.",
                true,
                "Czy jesteś tam? Czy mogę jeszcze w czymś pomóc?",
                "Przepraszam, osiągnęliśmy maksymalny czas rozmowy. Czy mogę Cię połączyć z konsultantem?",
                "Nie otrzymuję odpowiedzi. Kończę połączenie.",
                1000,
                5,
                5000L,
                100
        );

        // Recreate orchestrator with new properties
        StreamContextRegistry silenceRegistry = new StreamContextRegistry();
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
                silenceRegistry
        );
        callTimeoutHandler = new CallTimeoutHandler(
                silenceRegistry,
                speechSynthesisService,
                twilioTTSFallbackService,
                properties,
                eventPublisher,
                twilioMarkTracker
        );

        // Initialize
        orchestrator.initializePipeline(streamSid, testCall.getId());
        orchestrator.sendInitialGreeting(streamSid, tenantId, conversation.getId());

        // User has normal conversation
        String utterance1 = "I have a question";
        ConversationResponse response1 = ConversationResponse.of(
                conversation.getId(),
                "Yes, how can I help?",
                ConversationAction.PROVIDE_INFORMATION,
                ConversationState.INFO_QUERY,
                false,
                new HashMap<>(),
                0.0
        );

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId),
                eq(conversation.getId()),
                eq(utterance1)
        )).thenReturn(Result.success(response1));

        orchestrator.processTranscript(streamSid, utterance1, 0.90);

        // Simulate extended silence (>2s + >3s = >5s total)
        Thread.sleep(2500); // Wait for silence timeout
        callTimeoutHandler.checkSilenceTimeouts(); // Manual trigger

        // Verify silence prompt was sent
        verify(speechSynthesisService, atLeast(1)).speak(
                eq(streamSid),
                contains("Czy jesteś tam")
        );

        // Wait for extended silence
        Thread.sleep(3500);
        callTimeoutHandler.checkSilenceTimeouts(); // Manual trigger

        // Verify extended silence goodbye was sent
        verify(speechSynthesisService).speak(
                eq(streamSid),
                contains("Nie otrzymuję odpowiedzi")
        );

        orchestrator.finalizePipeline(streamSid);
    }

    @Test
    @DisplayName("Edge Case: Confidence at exact threshold boundary")
    void shouldHandleConfidenceAtExactThresholdBoundary() {
        // Initialize
        orchestrator.initializePipeline(streamSid, testCall.getId());
        orchestrator.sendInitialGreeting(streamSid, tenantId, conversation.getId());

        // Setup mock response for normal processing
        ConversationResponse normalResponse = ConversationResponse.of(
                conversation.getId(),
                "I understand",
                ConversationAction.PROVIDE_INFORMATION,
                ConversationState.INFO_QUERY,
                false,
                new HashMap<>(),
                0.0
        );

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId),
                eq(conversation.getId()),
                eq("unclear speech")
        )).thenReturn(Result.success(normalResponse));

        // Test with confidence exactly at threshold (0.6)
        Result<ConversationResponse> resultAtThreshold = orchestrator.processTranscript(
                streamSid,
                "unclear speech",
                0.6 // Exactly at threshold
        );

        // At threshold should be accepted (not trigger clarification)
        assertThat(resultAtThreshold.isSuccess()).isTrue();
        assertThat(resultAtThreshold.getValue()).isPresent();
        assertThat(resultAtThreshold.getValue().get().action())
                .isEqualTo(ConversationAction.PROVIDE_INFORMATION);
        verify(conversationService).processUtteranceWithOrchestration(any(), any(), eq("unclear speech"));

        // Test with confidence just below threshold (0.59)
        reset(speechSynthesisService);
        when(speechSynthesisService.speak(anyString(), anyString()))
                .thenReturn(Result.success(null));

        Result<ConversationResponse> resultBelowThreshold = orchestrator.processTranscript(
                streamSid,
                "very unclear",
                0.59 // Just below threshold
        );

        // Below threshold should trigger clarification
        assertThat(resultBelowThreshold.isSuccess()).isTrue();
        assertThat(resultBelowThreshold.getValue()).isPresent();
        assertThat(resultBelowThreshold.getValue().get().action())
                .isEqualTo(ConversationAction.REQUEST_CLARIFICATION);

        orchestrator.finalizePipeline(streamSid);
    }

    @Test
    @DisplayName("Edge Case: Pipeline cleanup with active errors")
    void shouldCleanUpPipelineWhenActiveErrorsExist() {
        // Initialize
        orchestrator.initializePipeline(streamSid, testCall.getId());
        orchestrator.sendInitialGreeting(streamSid, tenantId, conversation.getId());

        // Cause errors
        when(conversationService.processUtteranceWithOrchestration(any(), any(), any()))
                .thenReturn(Result.failure("Error"));

        orchestrator.processTranscript(streamSid, "Test", 0.90);
        orchestrator.processTranscript(streamSid, "Test 2", 0.90);

        // Cleanup should work even with active errors
        orchestrator.finalizePipeline(streamSid);

        // Verify cleanup completed
        assertThat(orchestrator.getConversationId(streamSid)).isEmpty();
        assertThat(orchestrator.getMetrics(streamSid)).isEmpty();
    }

    // ===================================================================================
    // Stage 10.2 - Additional Edge Cases
    // ===================================================================================

    @Test
    @DisplayName("Edge Case: Context switching - FAQ during booking flow preserves booking state")
    void shouldPreserveBookingStateWhenContextSwitchesToFAQ() {
        // Initialize
        orchestrator.initializePipeline(streamSid, testCall.getId());
        orchestrator.sendInitialGreeting(streamSid, tenantId, conversation.getId());

        // Turn 1: User starts booking
        String utterance1 = "I want to book an appointment";
        ConversationResponse response1 = ConversationResponse.of(
                conversation.getId(),
                "Great! What type of service do you need?",
                ConversationAction.CONTINUE_SLOT_FILLING,
                ConversationState.SLOT_FILLING,
                false,
                Map.of("intent", "booking"),
                0.25
        );

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId), eq(conversation.getId()), eq(utterance1)
        )).thenReturn(Result.success(response1));

        Result<ConversationResponse> result1 = orchestrator.processTranscript(streamSid, utterance1, 0.91);
        assertThat(result1.getValue()).isPresent();
        assertThat(result1.getValue().get().currentState()).isEqualTo(ConversationState.SLOT_FILLING);

        // Turn 2: User interrupts to ask FAQ
        String utterance2 = "Wait, what are your hours?";
        ConversationResponse response2 = ConversationResponse.of(
                conversation.getId(),
                "We're open Monday to Friday, 9 AM to 5 PM. Now, back to your booking - what service do you need?",
                ConversationAction.PROVIDE_INFORMATION,
                ConversationState.INFO_QUERY,
                false,
                Map.of("intent", "booking", "interrupted_for_faq", "true"),
                0.25
        );

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId), eq(conversation.getId()), eq(utterance2)
        )).thenReturn(Result.success(response2));

        Result<ConversationResponse> result2 = orchestrator.processTranscript(streamSid, utterance2, 0.89);
        assertThat(result2.isSuccess()).isTrue();
        assertThat(result2.getValue()).isPresent();
        assertThat(result2.getValue().get().currentState()).isEqualTo(ConversationState.INFO_QUERY);

        // Turn 3: User continues with booking
        String utterance3 = "OK, I need a haircut for tomorrow at 2 PM";
        ConversationResponse response3 = ConversationResponse.of(
                conversation.getId(),
                "Perfect! Tomorrow at 2 PM for a haircut. May I have your name and phone number?",
                ConversationAction.CONTINUE_SLOT_FILLING,
                ConversationState.SLOT_FILLING,
                false,
                Map.of("intent", "booking", "service_type", "haircut", "datetime_iso", "2026-02-07T14:00:00"),
                0.66
        );

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId), eq(conversation.getId()), eq(utterance3)
        )).thenReturn(Result.success(response3));

        Result<ConversationResponse> result3 = orchestrator.processTranscript(streamSid, utterance3, 0.93);
        assertThat(result3.isSuccess()).isTrue();
        assertThat(result3.getValue()).isPresent();
        assertThat(result3.getValue().get().currentState()).isEqualTo(ConversationState.SLOT_FILLING);
        assertThat(result3.getValue().get().accumulatedSlots())
                .containsEntry("service_type", "haircut")
                .containsEntry("datetime_iso", "2026-02-07T14:00:00");

        // Verify booking context was preserved across FAQ interruption
        verify(conversationService, times(3)).processUtteranceWithOrchestration(any(), any(), any());
        verify(callEscalationService, never()).executeEscalation(any(), any(), any());

        orchestrator.finalizePipeline(streamSid);
    }

    @Test
    @DisplayName("Edge Case: Action failure - booking service down, graceful handling")
    void shouldHandleBookingServiceDownGracefully() {
        // Initialize
        orchestrator.initializePipeline(streamSid, testCall.getId());
        orchestrator.sendInitialGreeting(streamSid, tenantId, conversation.getId());

        // Turn 1: User completes slot filling
        String utterance1 = "I want to book a haircut for tomorrow at 2 PM, my name is Jan Kowalski, phone +48123456789";
        ConversationResponse response1 = ConversationResponse.of(
                conversation.getId(),
                "Let me book that for you... I'm sorry, our booking system is temporarily unavailable. Would you like me to connect you with someone who can help?",
                ConversationAction.CONTINUE_SLOT_FILLING,
                ConversationState.SLOT_FILLING,
                false,
                Map.of(
                        "service_type", "haircut",
                        "datetime_iso", "2026-02-07T14:00:00",
                        "customer_name", "Jan Kowalski",
                        "phone_number", "+48123456789",
                        "action_failure", "booking_service_unavailable",
                        "suggested_action", "escalation"
                ),
                1.0
        );

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId), eq(conversation.getId()), eq(utterance1)
        )).thenReturn(Result.success(response1));

        Result<ConversationResponse> result1 = orchestrator.processTranscript(streamSid, utterance1, 0.94);
        assertThat(result1.isSuccess()).isTrue();
        assertThat(result1.getValue()).isPresent();
        assertThat(result1.getValue().get().accumulatedSlots())
                .containsEntry("action_failure", "booking_service_unavailable")
                .containsEntry("suggested_action", "escalation");

        // Verify graceful error handling
        verify(speechSynthesisService).speak(
                eq(streamSid),
                contains("temporarily unavailable")
        );

        // Verify escalation was offered (not crash)
        verify(speechSynthesisService).speak(
                eq(streamSid),
                contains("connect you with someone")
        );

        orchestrator.finalizePipeline(streamSid);
    }

    @Test
    @DisplayName("Edge Case: Ambiguous input requires multi-turn clarification")
    void shouldRequestClarificationForAmbiguousInput() {
        // Initialize
        orchestrator.initializePipeline(streamSid, testCall.getId());
        orchestrator.sendInitialGreeting(streamSid, tenantId, conversation.getId());

        // Turn 1: User provides ambiguous time
        String utterance1 = "I want to book for next week";
        ConversationResponse response1 = ConversationResponse.of(
                conversation.getId(),
                "I have several times available next week. Which day would you prefer - Monday, Wednesday, or Friday?",
                ConversationAction.CONTINUE_SLOT_FILLING,
                ConversationState.SLOT_FILLING,
                false,
                Map.of("ambiguous_input", "date_range", "available_days", "Mon,Wed,Fri"),
                0.33
        );

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId), eq(conversation.getId()), eq(utterance1)
        )).thenReturn(Result.success(response1));

        Result<ConversationResponse> result1 = orchestrator.processTranscript(streamSid, utterance1, 0.87);
        assertThat(result1.isSuccess()).isTrue();
        assertThat(result1.getValue()).isPresent();
        assertThat(result1.getValue().get().accumulatedSlots())
                .containsEntry("ambiguous_input", "date_range");

        // Turn 2: User clarifies day
        String utterance2 = "Monday works";
        ConversationResponse response2 = ConversationResponse.of(
                conversation.getId(),
                "Great! What time on Monday would you like? Morning or afternoon?",
                ConversationAction.CONTINUE_SLOT_FILLING,
                ConversationState.SLOT_FILLING,
                false,
                Map.of("preferred_day", "Monday", "needs_time_clarification", "true"),
                0.50
        );

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId), eq(conversation.getId()), eq(utterance2)
        )).thenReturn(Result.success(response2));

        Result<ConversationResponse> result2 = orchestrator.processTranscript(streamSid, utterance2, 0.90);
        assertThat(result2.isSuccess()).isTrue();
        assertThat(result2.getValue()).isPresent();
        assertThat(result2.getValue().get().accumulatedSlots())
                .containsEntry("preferred_day", "Monday");

        // Turn 3: User provides specific time
        String utterance3 = "10 AM";
        ConversationResponse response3 = ConversationResponse.of(
                conversation.getId(),
                "Perfect! Monday at 10 AM. May I have your name?",
                ConversationAction.CONTINUE_SLOT_FILLING,
                ConversationState.SLOT_FILLING,
                false,
                Map.of("datetime_iso", "2026-02-10T10:00:00"),
                0.75
        );

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId), eq(conversation.getId()), eq(utterance3)
        )).thenReturn(Result.success(response3));

        Result<ConversationResponse> result3 = orchestrator.processTranscript(streamSid, utterance3, 0.92);
        assertThat(result3.isSuccess()).isTrue();
        assertThat(result3.getValue()).isPresent();
        assertThat(result3.getValue().get().accumulatedSlots())
                .containsEntry("datetime_iso", "2026-02-10T10:00:00");

        // Verify multi-turn clarification succeeded
        verify(conversationService, times(3)).processUtteranceWithOrchestration(any(), any(), any());
        verify(callEscalationService, never()).executeEscalation(any(), any(), any());

        orchestrator.finalizePipeline(streamSid);
    }

    @Test
    @DisplayName("Edge Case: Partial LLM response handled gracefully")
    void shouldRecoverFromPartialLLMResponse() {
        // Initialize
        orchestrator.initializePipeline(streamSid, testCall.getId());
        orchestrator.sendInitialGreeting(streamSid, tenantId, conversation.getId());

        // Turn 1: LLM returns incomplete response (e.g., timeout, truncated JSON)
        String utterance1 = "I need help";
        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId), eq(conversation.getId()), eq(utterance1)
        )).thenReturn(Result.failure("LLM response incomplete or unparseable"));

        Result<ConversationResponse> result1 = orchestrator.processTranscript(streamSid, utterance1, 0.88);
        assertThat(result1.isSuccess()).isTrue();
        assertThat(result1.getValue()).isPresent();

        // System should handle error gracefully — error message delivered as information,
        // conversation remains live for the user to speak again
        ConversationResponse errorResponse = result1.getValue().get();
        assertThat(errorResponse.action()).isEqualTo(ConversationAction.PROVIDE_INFORMATION);

        // Turn 2: User repeats, LLM succeeds this time
        reset(conversationService);
        reset(speechSynthesisService);
        when(speechSynthesisService.speak(anyString(), anyString()))
                .thenReturn(Result.success(null));

        String utterance2 = "I need to book an appointment";
        ConversationResponse response2 = ConversationResponse.of(
                conversation.getId(),
                "Of course! I'd be happy to help you book an appointment. What service do you need?",
                ConversationAction.CONTINUE_SLOT_FILLING,
                ConversationState.SLOT_FILLING,
                false,
                new HashMap<>(),
                0.25
        );

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId), eq(conversation.getId()), eq(utterance2)
        )).thenReturn(Result.success(response2));

        Result<ConversationResponse> result2 = orchestrator.processTranscript(streamSid, utterance2, 0.93);
        assertThat(result2.isSuccess()).isTrue();
        assertThat(result2.getValue()).isPresent();
        assertThat(result2.getValue().get().currentState()).isEqualTo(ConversationState.SLOT_FILLING);

        // Verify conversation recovered after LLM failure
        verify(speechSynthesisService).speak(eq(streamSid), contains("book an appointment")); // Recovery

        orchestrator.finalizePipeline(streamSid);
    }

    @Test
    @DisplayName("Edge Case: Very low confidence on critical slot triggers escalation after retries")
    void shouldEscalateAfterRetriesOnVeryLowConfidenceCriticalSlot() {
        // Initialize
        orchestrator.initializePipeline(streamSid, testCall.getId());
        orchestrator.sendInitialGreeting(streamSid, tenantId, conversation.getId());

        // Turn 1: User provides phone number with very low confidence
        Result<ConversationResponse> result1 = orchestrator.processTranscript(
                streamSid,
                "mumble mumble 123", // Unintelligible phone number
                0.25 // Very low confidence
        );
        assertThat(result1.isSuccess()).isTrue();
        assertThat(result1.getValue()).isPresent();
        assertThat(result1.getValue().get().action()).isEqualTo(ConversationAction.REQUEST_CLARIFICATION);

        // Turn 2: Second attempt, still low confidence
        Result<ConversationResponse> result2 = orchestrator.processTranscript(
                streamSid,
                "uhh... 456... something",
                0.30 // Still low
        );
        assertThat(result2.isSuccess()).isTrue();
        assertThat(result2.getValue()).isPresent();
        assertThat(result2.getValue().get().action()).isEqualTo(ConversationAction.REQUEST_CLARIFICATION);

        // Turn 3: Third attempt, still low confidence - triggers escalation (after 3 consecutive low-confidence STT errors)
        Result<ConversationResponse> result3 = orchestrator.processTranscript(
                streamSid,
                "unclear audio",
                0.28
        );
        assertThat(result3.isSuccess()).isTrue();

        // Verify clarification was requested for first 2 attempts
        verify(speechSynthesisService, times(2)).speak(
                eq(streamSid),
                contains("nie dosłyszałem")
        );

        // Verify escalation was triggered after 3rd low-confidence attempt
        verify(callEscalationService).executeEscalation(
                eq(testCall.getId()),
                eq(tenantId),
                argThat(context -> {
                    String reason = (String) context.get("reason");
                    return reason != null && (reason.contains("auto_escalation") || reason.contains("critical_degradation"));
                })
        );

        orchestrator.finalizePipeline(streamSid);
    }
}
