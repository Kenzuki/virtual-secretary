package com.worksphere.secretary.telephony.application;

import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.domain.event.StreamStartedEvent;
import com.worksphere.secretary.telephony.domain.event.StreamStoppedEvent;
import com.worksphere.secretary.telephony.domain.event.StreamTerminationRequestedEvent;
import com.worksphere.secretary.telephony.domain.event.TwilioMarkSendRequestedEvent;
import com.worksphere.secretary.telephony.domain.model.Call;
import com.worksphere.secretary.telephony.domain.model.MediaStreamSession;
import com.worksphere.secretary.telephony.domain.model.StreamMetadata;
import com.worksphere.secretary.telephony.repository.CallRepository;
import com.worksphere.secretary.telephony.repository.MediaStreamSessionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Arrays;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("MediaStreamService — lifecycle and audio routing")
class MediaStreamServiceTest {

    @Mock private MediaStreamSessionRepository sessionRepository;
    @Mock private AudioBufferManager audioBufferManager;
    @Mock private SpeechProcessingService speechProcessingService;
    @Mock private SpeechSynthesisService speechSynthesisService;
    @Mock private CallRepository callRepository;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private TwilioMarkTracker twilioMarkTracker;
    @Mock private TransactionTemplate transactionTemplate;

    private MediaStreamService service;

    private static final String STREAM_SID = "MZ-media-stream-test";
    private static final String TWILIO_CALL_SID = "CA12345678901234567890123456789012";
    private static final UUID CALL_ID = UUID.randomUUID();
    private static final UUID TENANT_ID = UUID.randomUUID();
    private static final StreamMetadata METADATA =
            new StreamMetadata("PCMU", 8000, "inbound_track", Map.of());
    private static final String BASE64_AUDIO =
            Base64.getEncoder().encodeToString(new byte[]{1, 2, 3, 4});

    @BeforeEach
    void setUp() {
        service = new MediaStreamService(
                sessionRepository,
                audioBufferManager,
                speechProcessingService,
                speechSynthesisService,
                callRepository,
                eventPublisher,
                twilioMarkTracker,
                VoicePipelineProperties.withDefaults(),
                transactionTemplate
        );

        // Return the entity as-is so activeSessions gets the real MediaStreamSession
        lenient().when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // Execute TransactionCallback inline (no real transaction needed)
        lenient().doAnswer(inv -> {
            TransactionCallback<?> callback = inv.getArgument(0);
            return callback.doInTransaction(mock(TransactionStatus.class));
        }).when(transactionTemplate).execute(any());

        // Default STT/TTS responses to prevent NPE on isFailure() calls
        lenient().when(speechProcessingService.initializeForSession(any(), any()))
                .thenReturn(Result.success(null));
        lenient().when(speechSynthesisService.initializeForSession(any(), any(), any()))
                .thenReturn(Result.success(null));
        lenient().when(speechProcessingService.finalizeForSession(any()))
                .thenReturn(Result.success(null));
        lenient().when(speechSynthesisService.finalizeForSession(any()))
                .thenReturn(Result.success(null));
        lenient().when(speechProcessingService.processAudioChunk(any()))
                .thenReturn(Result.success(null));
    }

    // ─── Helpers ─────────────────────────────────────────────────────────────

    /** Puts a CONNECTED session into activeSessions. */
    private MediaStreamSession connectSession() {
        return service.handleConnected(STREAM_SID, CALL_ID, TWILIO_CALL_SID);
    }

    /** Advances the session to ACTIVE (CONNECTED → handleStart → ACTIVE). */
    private void startSession() {
        Call call = mock(Call.class);
        when(call.getTenantId()).thenReturn(TENANT_ID);
        when(callRepository.findById(CALL_ID)).thenReturn(Optional.of(call));
        connectSession();
        service.handleStart(STREAM_SID, METADATA);
    }

    // ─── handleConnected ─────────────────────────────────────────────────────

    @Test
    @DisplayName("should create session, register in activeSessions, and create audio buffers")
    void shouldCreateSession_andRegisterInActiveSessions_andCreateBuffers() {
        MediaStreamSession session = connectSession();

        assertThat(session).isNotNull();
        verify(sessionRepository).save(any(MediaStreamSession.class));
        verify(audioBufferManager).createBuffers(STREAM_SID);
    }

    // ─── handleStart ─────────────────────────────────────────────────────────

    @Test
    @DisplayName("should activate session and publish StreamStartedEvent on happy path")
    void shouldActivateSession_andPublishStreamStartedEvent() {
        startSession();

        verify(eventPublisher).publishEvent(any(StreamStartedEvent.class));
    }

    @Test
    @DisplayName("should return failure when no active session exists for start")
    void shouldReturnFailure_whenNoActiveSessionForStart() {
        Result<Void> result = service.handleStart(STREAM_SID, METADATA);

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent().get().asString().contains("No active session");
    }

    @Test
    @DisplayName("should return failure when call is not found")
    void shouldReturnFailure_whenCallNotFound() {
        connectSession();
        when(callRepository.findById(CALL_ID)).thenReturn(Optional.empty());

        Result<Void> result = service.handleStart(STREAM_SID, METADATA);

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent().get().asString().contains("Call not found");
    }

    @Test
    @DisplayName("should succeed and publish event even when STT initialization fails")
    void shouldContinueAndPublishEvent_whenSttInitFails() {
        Call call = mock(Call.class);
        when(call.getTenantId()).thenReturn(TENANT_ID);
        when(callRepository.findById(CALL_ID)).thenReturn(Optional.of(call));
        when(speechProcessingService.initializeForSession(STREAM_SID, CALL_ID))
                .thenReturn(Result.failure("STT unavailable"));
        connectSession();

        Result<Void> result = service.handleStart(STREAM_SID, METADATA);

        assertThat(result.isSuccess()).isTrue();
        verify(eventPublisher).publishEvent(any(StreamStartedEvent.class));
    }

    @Test
    @DisplayName("should succeed and publish event even when TTS initialization fails")
    void shouldContinueAndPublishEvent_whenTtsInitFails() {
        Call call = mock(Call.class);
        when(call.getTenantId()).thenReturn(TENANT_ID);
        when(callRepository.findById(CALL_ID)).thenReturn(Optional.of(call));
        when(speechSynthesisService.initializeForSession(any(), any(), any()))
                .thenReturn(Result.failure("TTS unavailable"));
        connectSession();

        Result<Void> result = service.handleStart(STREAM_SID, METADATA);

        assertThat(result.isSuccess()).isTrue();
        verify(eventPublisher).publishEvent(any(StreamStartedEvent.class));
    }

    // ─── handleMedia ─────────────────────────────────────────────────────────

    @Test
    @DisplayName("should skip STT processing when the audio buffer has speaking audio")
    void shouldSkipProcessing_whenAudioBufferHasSpeakingAudio() {
        startSession();
        when(audioBufferManager.hasSpeakingAudio(STREAM_SID)).thenReturn(true);

        service.handleMedia(STREAM_SID, 1L, BASE64_AUDIO);

        verify(speechProcessingService, never()).processAudioChunk(any());
    }

    @Test
    @DisplayName("should forward audio chunk to STT when not speaking")
    void shouldForwardAudioToStt_whenNotSpeaking() {
        startSession();
        when(audioBufferManager.hasSpeakingAudio(STREAM_SID)).thenReturn(false);

        service.handleMedia(STREAM_SID, 1L, BASE64_AUDIO);

        verify(speechProcessingService).processAudioChunk(
                argThat(c -> c.streamSid().equals(STREAM_SID)));
    }

    @Test
    @DisplayName("should be a no-op when no active session exists for media")
    void shouldBeNoOp_whenNoActiveSessionForMedia() {
        when(audioBufferManager.hasSpeakingAudio(STREAM_SID)).thenReturn(false);

        service.handleMedia(STREAM_SID, 1L, BASE64_AUDIO);

        verify(speechProcessingService, never()).processAudioChunk(any());
    }

    // ─── queueOutgoingAudio ───────────────────────────────────────────────────

    @Test
    @DisplayName("should buffer outgoing chunk when session is ACTIVE")
    void shouldBufferChunk_whenSessionIsActive() {
        startSession();
        byte[] audioData = new byte[]{10, 20, 30};

        service.queueOutgoingAudio(STREAM_SID, audioData);

        verify(audioBufferManager).bufferOutgoing(
                argThat(c -> Arrays.equals(c.audioData(), audioData)));
    }

    @Test
    @DisplayName("should be a no-op when session is CONNECTED but not yet ACTIVE")
    void shouldBeNoOp_whenSessionIsConnectedButNotActive() {
        connectSession(); // CONNECTED state, not ACTIVE
        byte[] audioData = new byte[]{10, 20, 30};

        service.queueOutgoingAudio(STREAM_SID, audioData);

        verify(audioBufferManager, never()).bufferOutgoing(any());
    }

    // ─── handleStop ──────────────────────────────────────────────────────────

    @Test
    @DisplayName("should stop session, finalize STT/TTS, publish StreamStoppedEvent, and clear resources")
    void shouldStopSession_finalizeResources_andPublishEvent() {
        startSession();
        clearInvocations(sessionRepository); // reset save() call count from setup

        Result<Void> result = service.handleStop(STREAM_SID);

        assertThat(result.isSuccess()).isTrue();
        verify(sessionRepository).save(any(MediaStreamSession.class)); // from session.stop()
        verify(speechProcessingService).finalizeForSession(STREAM_SID);
        verify(speechSynthesisService).finalizeForSession(STREAM_SID);
        verify(eventPublisher).publishEvent(any(StreamStoppedEvent.class));
        verify(audioBufferManager).clearBuffers(STREAM_SID);
        verify(twilioMarkTracker).cleanupForStream(STREAM_SID);
    }

    @Test
    @DisplayName("should return success even when no active session exists for stop")
    void shouldReturnSuccess_whenNoActiveSessionForStop() {
        Result<Void> result = service.handleStop(STREAM_SID);

        assertThat(result.isSuccess()).isTrue();
        verify(speechProcessingService).finalizeForSession(STREAM_SID);
        verify(speechSynthesisService).finalizeForSession(STREAM_SID);
        verify(eventPublisher).publishEvent(any(StreamStoppedEvent.class));
    }

    // ─── handleError ─────────────────────────────────────────────────────────

    @Test
    @DisplayName("should mark session as error, save, and clean up resources")
    void shouldMarkSessionAsError_andCleanResources() {
        connectSession();
        clearInvocations(sessionRepository);

        Result<Void> result = service.handleError(STREAM_SID, "Transport error");

        assertThat(result.isSuccess()).isTrue();
        verify(sessionRepository).save(any(MediaStreamSession.class));
        verify(audioBufferManager).clearBuffers(STREAM_SID);
        verify(twilioMarkTracker).cleanupForStream(STREAM_SID);
    }

    @Test
    @DisplayName("should return success even when no active session exists for error")
    void shouldReturnSuccess_whenNoActiveSessionForError() {
        Result<Void> result = service.handleError(STREAM_SID, "Transport error");

        assertThat(result.isSuccess()).isTrue();
        verify(audioBufferManager).clearBuffers(STREAM_SID);
        verify(twilioMarkTracker).cleanupForStream(STREAM_SID);
    }

    // ─── Event listeners ─────────────────────────────────────────────────────

    @Test
    @DisplayName("should mark stream as pending termination when StreamTerminationRequestedEvent is received")
    void shouldMarkPendingTermination_whenStreamTerminationRequested() {
        service.onStreamTerminationRequested(new StreamTerminationRequestedEvent(STREAM_SID));

        assertThat(service.isPendingTermination(STREAM_SID)).isTrue();
    }

    @Test
    @DisplayName("should forward mark to registered MarkSender when TwilioMarkSendRequestedEvent is received")
    void shouldForwardToMarkSender_whenMarkSendRequested_andSenderRegistered() {
        AtomicBoolean senderCalled = new AtomicBoolean(false);
        service.setMarkSender((_, _) -> senderCalled.set(true));

        service.onTwilioMarkSendRequested(new TwilioMarkSendRequestedEvent(STREAM_SID, "mark-001"));

        assertThat(senderCalled.get()).isTrue();
        verify(twilioMarkTracker, never()).resolveMark(any());
    }

    @Test
    @DisplayName("should resolve mark via TwilioMarkTracker when no MarkSender is registered")
    void shouldResolveMarkImmediately_whenNoSenderRegistered() {
        String markName = "mark-002";

        service.onTwilioMarkSendRequested(new TwilioMarkSendRequestedEvent(STREAM_SID, markName));

        verify(twilioMarkTracker).resolveMark(markName);
    }
}
