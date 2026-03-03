package com.worksphere.secretary.telephony.infrastructure.elevenlabs;

import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.application.AudioBufferManager;
import com.worksphere.secretary.telephony.config.ElevenLabsProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ElevenLabsTextToSpeechService")
class ElevenLabsTextToSpeechServiceTest {

    @Mock private ElevenLabsWebSocketClient webSocketClient;
    @Mock private AudioBufferManager audioBufferManager;
    @Mock private ElevenLabsProperties properties;
    @Mock private ElevenLabsCache cache;
    @Mock private ElevenLabsCircuitBreaker circuitBreaker;
    @Mock private ElevenLabsRestClient restClient;

    private ElevenLabsTextToSpeechService service;

    private static final String STREAM_SID = "MZ-elevenlabs-test-stream";
    private static final UUID CALL_ID = UUID.randomUUID();
    private static final String VOICE_ID = "test-voice-id";
    private static final String TEXT = "Hello, how can I help you?";

    private static final ElevenLabsProperties.VoiceSettings VOICE_SETTINGS =
            new ElevenLabsProperties.VoiceSettings(0.5, 0.75);
    private static final ElevenLabsProperties.WebSocketConfig WS_CONFIG =
            new ElevenLabsProperties.WebSocketConfig(
                    "wss://api.elevenlabs.io", Duration.ofSeconds(5), 3, Duration.ofSeconds(1)
            );

    @BeforeEach
    void setUp() {
        service = new ElevenLabsTextToSpeechService(
                webSocketClient, audioBufferManager, properties, cache, circuitBreaker, restClient
        );
        lenient().when(properties.voiceSettings()).thenReturn(VOICE_SETTINGS);
        lenient().when(properties.websocket()).thenReturn(WS_CONFIG);
        // Default: cache miss, both operations allowed
        lenient().when(cache.get(any(), any(), any())).thenReturn(Optional.empty());
        lenient().when(circuitBreaker.allowRequest(ElevenLabsCircuitBreaker.OperationType.CONNECT))
                .thenReturn(true);
        lenient().when(circuitBreaker.allowRequest(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE))
                .thenReturn(true);
    }

    // ─── Helper ───────────────────────────────────────────────────────────────

    private void startSessionSuccessfully() {
        when(webSocketClient.connect(STREAM_SID, VOICE_ID))
                .thenReturn(CompletableFuture.completedFuture(null));
        service.startSession(STREAM_SID, CALL_ID, VOICE_ID);
    }

    // ─── startSession ─────────────────────────────────────────────────────────

    @Test
    @DisplayName("should connect WebSocket and return success when circuit is closed")
    void shouldConnectWebSocketAndReturnSuccess_whenCircuitClosed() {
        when(webSocketClient.connect(STREAM_SID, VOICE_ID))
                .thenReturn(CompletableFuture.completedFuture(null));

        Result<Void> result = service.startSession(STREAM_SID, CALL_ID, VOICE_ID);

        assertThat(result.isSuccess()).isTrue();
        verify(webSocketClient).onAudioChunk(eq(STREAM_SID), any());
        verify(webSocketClient).onSpeakingComplete(eq(STREAM_SID), any());
        verify(circuitBreaker).recordSuccess(ElevenLabsCircuitBreaker.OperationType.CONNECT);
    }

    @Test
    @DisplayName("should return success in degraded mode when circuit is OPEN — REST fallback available")
    void shouldReturnSuccess_withDegradedSession_whenCircuitOpen() {
        when(circuitBreaker.allowRequest(ElevenLabsCircuitBreaker.OperationType.CONNECT)).thenReturn(false);

        Result<Void> result = service.startSession(STREAM_SID, CALL_ID, VOICE_ID);

        assertThat(result.isSuccess()).isTrue();
        verifyNoInteractions(webSocketClient);
    }

    @Test
    @DisplayName("should return failure and record failure when connection future fails")
    void shouldReturnFailureAndRecordFailure_whenConnectionThrows() {
        CompletableFuture<Void> failedFuture =
                CompletableFuture.failedFuture(new RuntimeException("Connection refused"));
        when(webSocketClient.connect(STREAM_SID, VOICE_ID)).thenReturn(failedFuture);

        Result<Void> result = service.startSession(STREAM_SID, CALL_ID, VOICE_ID);

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent().get().asString().contains("Failed to start TTS session");
        verify(circuitBreaker).recordFailure(ElevenLabsCircuitBreaker.OperationType.CONNECT);
    }

    // ─── synthesizeSpeech ─────────────────────────────────────────────────────

    @Test
    @DisplayName("should return failure when no TTS session exists")
    void shouldReturnFailure_whenNoSession() {
        Result<Void> result = service.synthesizeSpeech(STREAM_SID, TEXT);

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent().get().asString().contains("No active TTS session");
    }

    @Test
    @DisplayName("should return failure when text is blank")
    void shouldReturnFailure_whenTextIsBlank() {
        startSessionSuccessfully();

        Result<Void> result = service.synthesizeSpeech(STREAM_SID, "");

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent().get().asString()
                .contains("cannot be null or empty");
    }

    @Test
    @DisplayName("should serve from cache and skip WebSocket entirely on cache hit")
    void shouldServeFromCache_withoutCallingWebSocket() {
        startSessionSuccessfully();
        byte[] cachedChunk = new byte[]{10, 20, 30};
        when(cache.get(TEXT, VOICE_ID, VOICE_SETTINGS)).thenReturn(Optional.of(List.of(cachedChunk)));

        Result<Void> result = service.synthesizeSpeech(STREAM_SID, TEXT);

        assertThat(result.isSuccess()).isTrue();
        verify(audioBufferManager).markSpeakingStart(STREAM_SID);
        verify(audioBufferManager).bufferOutgoing(argThat(c -> c.streamSid().equals(STREAM_SID)));
        verify(audioBufferManager).markSpeakingEnd(STREAM_SID);
        verify(webSocketClient, never()).sendText(any(), any(), any());
    }

    @Test
    @DisplayName("should send via WebSocket on cache miss when circuit is closed")
    void shouldSendViaWebSocket_onCacheMiss() {
        startSessionSuccessfully();

        Result<Void> result = service.synthesizeSpeech(STREAM_SID, TEXT);

        assertThat(result.isSuccess()).isTrue();
        verify(audioBufferManager).markSpeakingStart(STREAM_SID);
        verify(webSocketClient).sendText(eq(STREAM_SID), eq(TEXT), any());
        verify(circuitBreaker).recordSuccess(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE);
    }

    @Test
    @DisplayName("should use REST fallback when circuit is OPEN for SYNTHESIZE")
    void shouldUseRestFallback_whenCircuitOpenForSynthesize() {
        startSessionSuccessfully();
        when(circuitBreaker.allowRequest(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE))
                .thenReturn(false);
        byte[] audioData = new byte[]{1, 2, 3, 4};
        when(restClient.synthesize(eq(TEXT), eq(VOICE_ID), any())).thenReturn(audioData);

        Result<Void> result = service.synthesizeSpeech(STREAM_SID, TEXT);

        assertThat(result.isSuccess()).isTrue();
        verify(audioBufferManager).bufferOutgoing(any());
        verify(cache).put(eq(TEXT), eq(VOICE_ID), any(), any());
        verify(webSocketClient, never()).sendText(any(), any(), any());
    }

    @Test
    @DisplayName("should fall back to REST when sendText throws")
    void shouldFallBackToRest_whenSendTextThrows() {
        startSessionSuccessfully();
        doThrow(new RuntimeException("WebSocket write error"))
                .when(webSocketClient).sendText(any(), any(), any());
        byte[] audioData = new byte[]{5, 6, 7};
        when(restClient.synthesize(any(), any(), any())).thenReturn(audioData);

        Result<Void> result = service.synthesizeSpeech(STREAM_SID, TEXT);

        assertThat(result.isSuccess()).isTrue();
        verify(circuitBreaker).recordFailure(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE);
        verify(restClient).synthesize(any(), any(), any());
    }

    @Test
    @DisplayName("should return failure when both WebSocket and REST synthesis fail")
    void shouldReturnFailure_whenBothWebSocketAndRestFail() {
        startSessionSuccessfully();
        doThrow(new RuntimeException("WebSocket unavailable"))
                .when(webSocketClient).sendText(any(), any(), any());
        when(restClient.synthesize(any(), any(), any())).thenReturn(null);

        Result<Void> result = service.synthesizeSpeech(STREAM_SID, TEXT);

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent().get().asString().contains("REST TTS synthesis");
    }

    // ─── stopSession ──────────────────────────────────────────────────────────

    @Test
    @DisplayName("should disconnect WebSocket and return success when session exists")
    void shouldDisconnectAndCleanUp_whenSessionExists() {
        startSessionSuccessfully();

        Result<Void> result = service.stopSession(STREAM_SID);

        assertThat(result.isSuccess()).isTrue();
        verify(webSocketClient).disconnect(STREAM_SID);
    }

    @Test
    @DisplayName("should return failure when disconnect throws")
    void shouldReturnFailure_whenDisconnectThrows() {
        startSessionSuccessfully();
        doThrow(new RuntimeException("Disconnect error")).when(webSocketClient).disconnect(STREAM_SID);

        Result<Void> result = service.stopSession(STREAM_SID);

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent().get().asString().contains("Failed to stop TTS session");
    }
}
