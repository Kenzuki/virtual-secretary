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
 * Integration test for graceful degradation functionality.
 * <p>
 * Stage 10.1 - Phase 4: Graceful Degradation
 * <p>
 * Tests:
 * 1. Level 1 (Minor): Fallback to Twilio TTS when ElevenLabs fails
 * 2. Level 2 (Moderate): Proactive escalation offer
 * 3. Level 3 (Critical): Forced escalation with all fallbacks
 * 4. Degradation level transitions based on error counts
 */
@DisplayName("Graceful Degradation Integration Test")
class GracefulDegradationTest {

    private VoiceProcessingOrchestrator orchestrator;
    private ConversationApplicationService conversationService;
    private SpeechSynthesisService speechSynthesisService;
    private TwilioTTSFallbackService twilioTTSFallbackService;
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
        streamSid = "MS-test-degradation";

        // Create test call
        testCall = Call.initiate(
                tenantId,
                TwilioCallSid.of("CA12345678901234567890123456789012"),
                CallerId.of("+48123456789"),
                null,
                CallDirection.INBOUND
        );
        testCall.answer();

        // Create test session
        MediaStreamSession testSession = MediaStreamSession.start(testCall.getId(), streamSid, "CA-test-call-sid");

        // Mock dependencies
        CallRepository callRepository = mock(CallRepository.class);
        MediaStreamSessionRepository sessionRepository = mock(MediaStreamSessionRepository.class);
        conversationService = mock(ConversationApplicationService.class);
        speechSynthesisService = mock(SpeechSynthesisService.class);
        twilioTTSFallbackService = mock(TwilioTTSFallbackService.class);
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
                3000L,
                3,
                true,
                true,
                300L,
                30L,
                15L,
                "Mamy problemy. Czy połączyć z konsultantem?",
                "Poważne problemy. Łączę z konsultantem.",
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
        when(sessionRepository.findByStreamSid(streamSid)).thenReturn(Optional.of(testSession));

        // Setup conversation mock
        conversation = Conversation.start(tenantId, testCall.getCallerId());
        when(conversationService.startConversation(tenantId, testCall.getCallerId()))
                .thenReturn(conversation);

        // Setup escalation mock
        when(callEscalationService.executeEscalation(any(), any(), any()))
                .thenReturn(Result.success(null));

        // Setup Twilio TTS fallback mock
        when(twilioTTSFallbackService.isAvailable(anyString())).thenReturn(true);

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
    @DisplayName("Level 1 (Minor): Fallback to Twilio TTS when ElevenLabs fails")
    void testMinorDegradation_TwilioTTSFallback() {
        // Given: Pipeline is initialized
        orchestrator.initializePipeline(streamSid, testCall.getId());

        // And: ElevenLabs TTS fails but Twilio TTS succeeds
        when(speechSynthesisService.speak(anyString(), anyString()))
                .thenReturn(Result.failure("ElevenLabs API error"));
        when(twilioTTSFallbackService.speak(anyString(), anyString()))
                .thenReturn(Result.success(null));

        // And: LLM processes successfully
        ConversationResponse llmResponse = ConversationResponse.of(
                conversation.getId(),
                "Rozumiem, mogę pomóc.",
                ConversationAction.PROVIDE_INFORMATION,
                ConversationState.INFO_QUERY,
                false,
                new HashMap<>(),
                0.95
        );
        when(conversationService.processUtteranceWithOrchestration(eq(tenantId), any(), anyString()))
                .thenReturn(Result.success(llmResponse));

        // When: User speaks
        Result<ConversationResponse> result = orchestrator.processTranscript(
                streamSid,
                "Witam, potrzebuję pomocy",
                0.9
        );

        // Then: Response succeeds despite TTS failure
        assertThat(result.isSuccess()).isTrue();

        // And: Twilio TTS fallback was used
        verify(twilioTTSFallbackService).speak(eq(streamSid), eq("Rozumiem, mogę pomóc."));

        // And: No escalation triggered (minor degradation)
        verify(callEscalationService, never()).executeEscalation(any(), any(), any());
    }

    @Test
    @DisplayName("Level 2 (Moderate): Proactive escalation offer after multiple errors")
    void testModerateDegradation_ProactiveEscalationOffer() {
        // Given: Pipeline is initialized
        orchestrator.initializePipeline(streamSid, testCall.getId());

        // And: LLM succeeds but with low quality (simulating degradation)
        ConversationResponse llmResponse = ConversationResponse.of(
                conversation.getId(),
                "Przepraszam, nie zrozumiałem",
                ConversationAction.REQUEST_CLARIFICATION,
                ConversationState.INFO_QUERY,
                true,
                new HashMap<>(),
                0.5
        );
        when(conversationService.processUtteranceWithOrchestration(eq(tenantId), any(), anyString()))
                .thenReturn(Result.success(llmResponse));

        // And: TTS fails twice
        when(speechSynthesisService.speak(anyString(), anyString()))
                .thenReturn(Result.failure("TTS error"));
        when(twilioTTSFallbackService.speak(anyString(), anyString()))
                .thenReturn(Result.success(null));

        // When: Process two transcripts (to accumulate errors)
        orchestrator.processTranscript(streamSid, "First utterance", 0.9);
        Result<ConversationResponse> result = orchestrator.processTranscript(streamSid, "Second utterance", 0.9);

        // Then: Escalation offer is presented
        assertThat(result.isSuccess()).isTrue();

        // And: Offer message was spoken
        verify(speechSynthesisService, atLeastOnce())
                .speak(eq(streamSid), contains("problemy"));
    }

    @Test
    @DisplayName("Level 3 (Critical): Forced escalation on critical failures")
    void testCriticalDegradation_ForcedEscalation() {
        // Given: Pipeline is initialized
        orchestrator.initializePipeline(streamSid, testCall.getId());

        // And: LLM fails repeatedly
        when(conversationService.processUtteranceWithOrchestration(eq(tenantId), any(), anyString()))
                .thenReturn(Result.failure("LLM service unavailable"));

        // And: TTS also fails (but fallback works)
        when(speechSynthesisService.speak(anyString(), anyString()))
                .thenReturn(Result.failure("TTS error"));
        when(twilioTTSFallbackService.speak(anyString(), anyString()))
                .thenReturn(Result.success(null));

        // When: Process 3 transcripts (to reach critical threshold)
        orchestrator.processTranscript(streamSid, "First", 0.9);
        orchestrator.processTranscript(streamSid, "Second", 0.9);
        orchestrator.processTranscript(streamSid, "Third", 0.9);

        // Then: Critical escalation is forced
        verify(callEscalationService).executeEscalation(
                eq(testCall.getId()),
                eq(tenantId),
                argThat(context ->
                        context.containsKey("reason") &&
                                ("critical_degradation".equals(context.get("reason")) ||
                                        "auto_escalation".equals(context.get("reason")))
                )
        );

        // And: Critical message was attempted via all TTS methods
        verify(twilioTTSFallbackService, atLeastOnce()).speak(eq(streamSid), anyString());
    }

    @Test
    @DisplayName("Degradation recovers when services return to normal")
    void testDegradationRecovery() {
        // Given: Pipeline is initialized
        orchestrator.initializePipeline(streamSid, testCall.getId());

        // And: Initial TTS failure (minor degradation)
        when(speechSynthesisService.speak(anyString(), anyString()))
                .thenReturn(Result.failure("Temporary TTS error"));
        when(twilioTTSFallbackService.speak(anyString(), anyString()))
                .thenReturn(Result.success(null));

        ConversationResponse llmResponse = ConversationResponse.of(
                conversation.getId(),
                "Test response",
                ConversationAction.PROVIDE_INFORMATION,
                ConversationState.INFO_QUERY,
                false,
                new HashMap<>(),
                0.95
        );
        when(conversationService.processUtteranceWithOrchestration(eq(tenantId), any(), anyString()))
                .thenReturn(Result.success(llmResponse));

        // When: First transcript with TTS failure
        orchestrator.processTranscript(streamSid, "First utterance", 0.9);

        // And: Services recover
        when(speechSynthesisService.speak(anyString(), anyString()))
                .thenReturn(Result.success(null));

        // And: Second transcript succeeds
        Result<ConversationResponse> result = orchestrator.processTranscript(streamSid, "Second utterance", 0.9);

        // Then: Processing succeeds
        assertThat(result.isSuccess()).isTrue();

        // And: Primary TTS is used (not fallback) on second call
        verify(speechSynthesisService, atLeast(2)).speak(anyString(), anyString());

        // And: No escalation triggered
        verify(callEscalationService, never()).executeEscalation(any(), any(), any());
    }

    @Test
    @DisplayName("All TTS methods fail at critical level - silent escalation")
    void testAllTTSFailures_SilentEscalation() {
        // Given: Pipeline is initialized
        orchestrator.initializePipeline(streamSid, testCall.getId());

        // And: ALL TTS methods fail (worst case)
        when(speechSynthesisService.speak(anyString(), anyString()))
                .thenReturn(Result.failure("Primary TTS down"));
        when(twilioTTSFallbackService.speak(anyString(), anyString()))
                .thenReturn(Result.failure("Fallback TTS down"));

        // And: LLM also fails
        when(conversationService.processUtteranceWithOrchestration(eq(tenantId), any(), anyString()))
                .thenReturn(Result.failure("LLM unavailable"));

        // When: Process 3 transcripts to trigger critical escalation
        orchestrator.processTranscript(streamSid, "First", 0.9);
        orchestrator.processTranscript(streamSid, "Second", 0.9);
        orchestrator.processTranscript(streamSid, "Third", 0.9);

        // Then: Escalation still happens even without TTS
        verify(callEscalationService).executeEscalation(
                eq(testCall.getId()),
                eq(tenantId),
                argThat(context -> context.containsKey("reason"))
        );
    }

    @Test
    @DisplayName("STT errors trigger critical escalation after 3 errors")
    void testSTTErrors_FasterCriticalEscalation() {
        // Given: Pipeline is initialized
        orchestrator.initializePipeline(streamSid, testCall.getId());

        // And: Services are working
        when(speechSynthesisService.speak(anyString(), anyString()))
                .thenReturn(Result.success(null));

        ConversationResponse.of(
                conversation.getId(),
                properties.lowConfidenceClarificationMessage(),
                ConversationAction.REQUEST_CLARIFICATION,
                ConversationState.INFO_QUERY,
                true,
                new HashMap<>(),
                0.0
        );

        // When: Process 3 low confidence transcripts (STT errors reach CRITICAL threshold)
        orchestrator.processTranscript(streamSid, "mumble", 0.3);
        orchestrator.processTranscript(streamSid, "more mumble", 0.2);
        orchestrator.processTranscript(streamSid, "still mumbling", 0.4);

        // Then: Critical degradation escalation is triggered on 3rd STT error
        verify(callEscalationService).executeEscalation(
                eq(testCall.getId()),
                eq(tenantId),
                argThat(context ->
                        context.containsKey("reason") &&
                                ("critical_degradation".equals(context.get("reason")) ||
                                        "auto_escalation".equals(context.get("reason")))
                )
        );
    }
}
