package com.worksphere.secretary.telephony.application;

import com.worksphere.secretary.conversation.application.ConversationApplicationService;
import org.springframework.context.ApplicationEventPublisher;
import com.worksphere.secretary.conversation.application.dto.ConversationResponse;
import com.worksphere.secretary.conversation.domain.model.*;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.domain.event.StreamStartedEvent;
import com.worksphere.secretary.telephony.domain.event.StreamStoppedEvent;
import com.worksphere.secretary.telephony.domain.model.Call;
import com.worksphere.secretary.telephony.domain.model.CallDirection;
import com.worksphere.secretary.telephony.domain.model.MediaStreamSession;
import com.worksphere.secretary.telephony.repository.CallRepository;
import com.worksphere.secretary.telephony.repository.MediaStreamSessionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VoiceProcessingOrchestratorTest {

    @Mock
    private ConversationApplicationService conversationService;

    @Mock
    private SpeechSynthesisService speechSynthesisService;

    @Mock
    private TwilioTTSFallbackService twilioTTSFallbackService;

    @Mock
    private CallRepository callRepository;

    @Mock
    private MediaStreamSessionRepository sessionRepository;

    @Mock
    private CallEscalationService callEscalationService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private VoiceProcessingOrchestrator orchestrator;

    private static final String STREAM_SID = "test-stream-sid";
    private static final UUID CALL_ID = UUID.randomUUID();
    private static final UUID TENANT_ID = UUID.randomUUID();
    private static final String CALLER_NUMBER = "+48123456789";

    @BeforeEach
    void setUp() {
        TwilioMarkTracker twilioMarkTracker = new TwilioMarkTracker();

        VoicePipelineProperties properties = new VoicePipelineProperties(
                0.6,
                2000L,
                "Przepraszam, nie dosłyszałem.",
                "Przepraszam, wystąpił problem.",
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
    void initializePipeline_shouldCreateConversation_whenCallExists() {
        // Given
        Call call = createTestCall();
        Conversation conversation = createTestConversation();

        when(callRepository.findById(CALL_ID)).thenReturn(Optional.of(call));
        when(conversationService.startConversation(eq(TENANT_ID), any(CallerId.class)))
                .thenReturn(conversation);

        // When
        Result<Conversation> result = orchestrator.initializePipeline(STREAM_SID, CALL_ID);

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isPresent();

        verify(callRepository).findById(CALL_ID);
        verify(conversationService).startConversation(eq(TENANT_ID), any(CallerId.class));

        // Verify conversation mapping
        Optional<UUID> conversationId = orchestrator.getConversationId(STREAM_SID);
        assertThat(conversationId).isPresent();

        // Verify metrics initialized
        Optional<VoiceProcessingMetrics> metrics = orchestrator.getMetrics(STREAM_SID);
        assertThat(metrics).isPresent();
    }

    @Test
    void initializePipeline_shouldFail_whenCallNotFound() {
        // Given
        when(callRepository.findById(CALL_ID)).thenReturn(Optional.empty());

        // When
        Result<Conversation> result = orchestrator.initializePipeline(STREAM_SID, CALL_ID);

        // Then
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).contains("Call not found");

        verify(callRepository).findById(CALL_ID);
        verifyNoInteractions(conversationService);
    }

    @Test
    void processTranscript_shouldProcessThroughPipeline_whenConfidenceAboveThreshold() {
        // Given
        setupPipelineContext();

        String transcript = "Chciałbym umówić wizytę";
        double confidence = 0.85;

        // Get the conversation ID from the orchestrator
        UUID conversationId = orchestrator.getConversationId(STREAM_SID).orElseThrow();

        ConversationResponse mockResponse = ConversationResponse.of(
                conversationId,
                "Oczywiście, na kiedy?",
                ConversationAction.CONTINUE_SLOT_FILLING,
                ConversationState.SLOT_FILLING,
                false,
                Collections.emptyMap(),
                0.5
        );

        when(conversationService.processUtteranceWithOrchestration(eq(TENANT_ID), eq(conversationId), eq(transcript)))
                .thenReturn(Result.success(mockResponse));
        when(speechSynthesisService.speak(STREAM_SID, mockResponse.responseText()))
                .thenReturn(Result.success(null));

        // When
        Result<ConversationResponse> result = orchestrator.processTranscript(STREAM_SID, transcript, confidence);

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isPresent();
        assertThat(result.getValue().get().responseText()).isEqualTo("Oczywiście, na kiedy?");

        verify(speechSynthesisService).speak(STREAM_SID, mockResponse.responseText());
    }

    @Test
    void processTranscript_shouldRequestClarification_whenConfidenceBelowThreshold() {
        // Given
        setupPipelineContext();

        String transcript = "hmm... może...";
        double confidence = 0.4; // Below 0.6 threshold

        when(speechSynthesisService.speak(eq(STREAM_SID), anyString()))
                .thenReturn(Result.success(null));

        // When
        Result<ConversationResponse> result = orchestrator.processTranscript(STREAM_SID, transcript, confidence);

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isPresent();

        ConversationResponse response = result.getValue().get();
        assertThat(response.requiresClarification()).isTrue();
        assertThat(response.responseText()).contains("nie dosłyszałem");

        verify(speechSynthesisService).speak(eq(STREAM_SID), contains("nie dosłyszałem"));
        // Should not call processUtteranceWithOrchestration for low confidence
        verify(conversationService, never()).processUtteranceWithOrchestration(any(), any(), any());
    }

    @Test
    void processTranscript_shouldHandleError_whenConversationProcessingFails() {
        // Given
        setupPipelineContext();

        String transcript = "Test transcript";
        double confidence = 0.85;

        when(conversationService.processUtteranceWithOrchestration(eq(TENANT_ID), any(UUID.class), eq(transcript)))
                .thenReturn(Result.failure("LLM error"));
        when(speechSynthesisService.speak(eq(STREAM_SID), anyString()))
                .thenReturn(Result.success(null));

        // When
        Result<ConversationResponse> result = orchestrator.processTranscript(STREAM_SID, transcript, confidence);

        // Then
        assertThat(result.isSuccess()).isTrue(); // Graceful degradation
        assertThat(result.getValue()).isPresent();

        ConversationResponse response = result.getValue().get();
        assertThat(response.action()).isEqualTo(ConversationAction.PROVIDE_INFORMATION);
        assertThat(response.currentState()).isEqualTo(ConversationState.INFO_QUERY);

        verify(speechSynthesisService).speak(eq(STREAM_SID), contains("problem"));
    }

    @Test
    void finalizePipeline_shouldCleanupResources() {
        // Given
        setupPipelineContext();

        // When
        orchestrator.finalizePipeline(STREAM_SID);

        // Then
        Optional<UUID> conversationId = orchestrator.getConversationId(STREAM_SID);
        assertThat(conversationId).isEmpty();

        Optional<VoiceProcessingMetrics> metrics = orchestrator.getMetrics(STREAM_SID);
        assertThat(metrics).isEmpty();
    }

    @Test
    @DisplayName("onStreamStarted initializes pipeline and sends greeting")
    void onStreamStarted_shouldInitializePipelineAndSendGreeting() {
        // Given
        Call call = createTestCall();
        Conversation conversation = createTestConversation();

        when(callRepository.findById(CALL_ID)).thenReturn(Optional.of(call));
        when(conversationService.startConversation(eq(TENANT_ID), any(CallerId.class)))
                .thenReturn(conversation);
        when(speechSynthesisService.speak(eq(STREAM_SID), anyString()))
                .thenReturn(Result.success(null));

        StreamStartedEvent event = new StreamStartedEvent(STREAM_SID, CALL_ID, TENANT_ID);

        // When
        orchestrator.onStreamStarted(event);

        // Then: pipeline initialized
        Optional<UUID> conversationId = orchestrator.getConversationId(STREAM_SID);
        assertThat(conversationId).isPresent();
        assertThat(conversationId.get()).isEqualTo(conversation.getId());

        // Then: greeting sent via TTS
        verify(speechSynthesisService).speak(eq(STREAM_SID), anyString());
    }

    @Test
    @DisplayName("onStreamStarted logs error when call not found")
    void onStreamStarted_shouldLogError_whenCallNotFound() {
        // Given
        when(callRepository.findById(CALL_ID)).thenReturn(Optional.empty());

        StreamStartedEvent event = new StreamStartedEvent(STREAM_SID, CALL_ID, TENANT_ID);

        // When: does not throw
        orchestrator.onStreamStarted(event);

        // Then: no pipeline context registered
        assertThat(orchestrator.getConversationId(STREAM_SID)).isEmpty();
        verifyNoInteractions(speechSynthesisService);
    }

    @Test
    @DisplayName("onStreamStopped finalizes the pipeline")
    void onStreamStopped_shouldFinalizePipeline() {
        // Given
        setupPipelineContext();
        assertThat(orchestrator.getConversationId(STREAM_SID)).isPresent();

        StreamStoppedEvent event = new StreamStoppedEvent(STREAM_SID);

        // When
        orchestrator.onStreamStopped(event);

        // Then: context removed
        assertThat(orchestrator.getConversationId(STREAM_SID)).isEmpty();
        assertThat(orchestrator.getMetrics(STREAM_SID)).isEmpty();
    }

    // Helper methods

    private void setupPipelineContext() {
        Call call = createTestCall();
        Conversation conversation = createTestConversation();
        MediaStreamSession session = MediaStreamSession.start(CALL_ID, STREAM_SID, "CA12345678901234567890123456789012");

        lenient().when(callRepository.findById(CALL_ID)).thenReturn(Optional.of(call));
        lenient().when(conversationService.startConversation(eq(TENANT_ID), any(CallerId.class)))
                .thenReturn(conversation);
        lenient().when(sessionRepository.findByStreamSid(STREAM_SID)).thenReturn(Optional.of(session));

        // Initialize pipeline
        orchestrator.initializePipeline(STREAM_SID, CALL_ID);
    }

    private Call createTestCall() {
        return Call.initiate(
                TENANT_ID,
                new com.worksphere.secretary.telephony.domain.model.TwilioCallSid("CA12345678901234567890123456789012"),
                CallerId.of(CALLER_NUMBER),
                "+48987654321",
                CallDirection.INBOUND
        );
    }

    private Conversation createTestConversation() {
        return Conversation.start(TENANT_ID, CallerId.of(CALLER_NUMBER));
    }
}
