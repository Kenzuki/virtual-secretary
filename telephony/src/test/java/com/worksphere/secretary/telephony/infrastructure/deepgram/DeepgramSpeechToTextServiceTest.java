package com.worksphere.secretary.telephony.infrastructure.deepgram;

import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.domain.model.AudioChunk;
import com.worksphere.secretary.telephony.domain.model.TranscriptSegment;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("DeepgramSpeechToTextService")
class DeepgramSpeechToTextServiceTest {

    @Mock private DeepgramWebSocketClient webSocketClient;

    private DeepgramSpeechToTextService service;

    private static final String STREAM_SID = "MZ-deepgram-test-stream";
    private static final UUID CALL_ID = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new DeepgramSpeechToTextService(webSocketClient);
    }

    // ─── Helpers ─────────────────────────────────────────────────────────────

    private static DeepgramTranscriptResponse finalResponse(String text) {
        return new DeepgramTranscriptResponse(
                new DeepgramTranscriptResponse.Channel(
                        List.of(new DeepgramTranscriptResponse.Alternative(text, 0.95, List.of()))
                ),
                null, "Results", true
        );
    }

    private static DeepgramTranscriptResponse interimResponse(String text) {
        return new DeepgramTranscriptResponse(
                new DeepgramTranscriptResponse.Channel(
                        List.of(new DeepgramTranscriptResponse.Alternative(text, 0.7, List.of()))
                ),
                null, "Results", false
        );
    }

    private void startSessionSuccessfully() {
        when(webSocketClient.connect(STREAM_SID)).thenReturn(CompletableFuture.completedFuture(null));
        service.startSession(STREAM_SID, CALL_ID);
    }

    // ─── startSession ─────────────────────────────────────────────────────────

    @Test
    @DisplayName("should return success when connection is established")
    void shouldReturnSuccess_whenConnectionEstablished() {
        when(webSocketClient.connect(STREAM_SID)).thenReturn(CompletableFuture.completedFuture(null));

        Result<Void> result = service.startSession(STREAM_SID, CALL_ID);

        assertThat(result.isSuccess()).isTrue();
        verify(webSocketClient).connect(STREAM_SID);
    }

    @Test
    @DisplayName("should return success even when connection fails asynchronously — fire-and-forget")
    void shouldReturnSuccess_evenWhenConnectionFailsAsynchronously() {
        CompletableFuture<Void> failedFuture = new CompletableFuture<>();
        failedFuture.completeExceptionally(new RuntimeException("Connection refused"));
        when(webSocketClient.connect(STREAM_SID)).thenReturn(failedFuture);

        // startSession() chains .exceptionally() which runs when future fails, but
        // startSession() itself returns Result.success() before the future resolves
        Result<Void> result = service.startSession(STREAM_SID, CALL_ID);

        assertThat(result.isSuccess()).isTrue();
    }

    @Test
    @DisplayName("should return failure when connect() throws synchronously")
    void shouldReturnFailure_whenConnectThrowsSynchronously() {
        when(webSocketClient.connect(STREAM_SID)).thenThrow(new RuntimeException("Network unreachable"));

        Result<Void> result = service.startSession(STREAM_SID, CALL_ID);

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent().get().asString().contains("Failed to start STT session");
    }

    // ─── processAudioChunk ────────────────────────────────────────────────────

    @Test
    @DisplayName("should send audio to WebSocket when an active session exists")
    void shouldSendAudioToWebSocket_whenSessionExists() {
        startSessionSuccessfully();
        byte[] audioData = new byte[]{1, 2, 3};
        AudioChunk chunk = new AudioChunk(STREAM_SID, 1L, audioData, Instant.now());

        Result<Void> result = service.processAudioChunk(chunk);

        assertThat(result.isSuccess()).isTrue();
        verify(webSocketClient).sendAudio(STREAM_SID, audioData);
    }

    @Test
    @DisplayName("should return failure when no active STT session exists for the stream")
    void shouldReturnFailure_whenNoSessionForAudioChunk() {
        byte[] audioData = new byte[]{1, 2, 3};
        AudioChunk chunk = new AudioChunk(STREAM_SID, 1L, audioData, Instant.now());

        Result<Void> result = service.processAudioChunk(chunk);

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent().get().asString().contains("No active STT session");
    }

    @Test
    @DisplayName("should return failure when sendAudio throws")
    void shouldReturnFailure_whenSendAudioThrows() {
        startSessionSuccessfully();
        doThrow(new RuntimeException("Write error")).when(webSocketClient).sendAudio(eq(STREAM_SID), any());
        AudioChunk chunk = new AudioChunk(STREAM_SID, 1L, new byte[]{1}, Instant.now());

        Result<Void> result = service.processAudioChunk(chunk);

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent().get().asString().contains("Failed to process audio chunk");
    }

    // ─── stopSession ──────────────────────────────────────────────────────────

    @Test
    @DisplayName("should return success with accumulated final transcript when session is stopped")
    void shouldReturnSuccessWithFinalTranscript_whenSessionStopped() {
        startSessionSuccessfully();

        // Register callback to activate onTranscript registration
        service.onTranscriptSegment(STREAM_SID, _ -> {});

        // Capture the callback registered with the WebSocket client
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Consumer<DeepgramTranscriptResponse>> captor =
                ArgumentCaptor.forClass(Consumer.class);
        verify(webSocketClient).onTranscript(eq(STREAM_SID), captor.capture());

        // Simulate two final transcript responses arriving
        captor.getValue().accept(finalResponse("hello"));
        captor.getValue().accept(finalResponse("world"));

        Result<String> result = service.stopSession(STREAM_SID);

        assertThat(result.isSuccess()).isTrue();
        String transcript = result.getValue().orElse("");
        assertThat(transcript).contains("hello").contains("world");
    }

    @Test
    @DisplayName("should return success with empty string when stopping an unknown session")
    void shouldReturnSuccessWithEmptyString_whenStoppingUnknownSession() {
        Result<String> result = service.stopSession("unknown-stream-sid");

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isPresent().get().asString().isEmpty();
    }

    // ─── onTranscriptSegment ──────────────────────────────────────────────────

    @Test
    @DisplayName("should invoke registered callback with final segment when transcript arrives")
    void shouldInvokeCallbackWithFinalSegment_whenTranscriptArrives() {
        startSessionSuccessfully();

        List<TranscriptSegment> received = new ArrayList<>();
        service.onTranscriptSegment(STREAM_SID, received::add);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Consumer<DeepgramTranscriptResponse>> captor =
                ArgumentCaptor.forClass(Consumer.class);
        verify(webSocketClient).onTranscript(eq(STREAM_SID), captor.capture());

        captor.getValue().accept(finalResponse("hello there"));

        assertThat(received).hasSize(1);
        assertThat(received.getFirst().isFinal()).isTrue();
        assertThat(received.getFirst().text()).isEqualTo("hello there");
    }

    @Test
    @DisplayName("should accumulate only final segments — interim segments are excluded from transcript")
    void shouldAccumulateOnlyFinalSegments_inTranscript() {
        startSessionSuccessfully();

        service.onTranscriptSegment(STREAM_SID, _ -> {});

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Consumer<DeepgramTranscriptResponse>> captor =
                ArgumentCaptor.forClass(Consumer.class);
        verify(webSocketClient).onTranscript(eq(STREAM_SID), captor.capture());

        captor.getValue().accept(finalResponse("first final"));
        captor.getValue().accept(interimResponse("interim partial"));
        captor.getValue().accept(finalResponse("second final"));

        Result<String> result = service.stopSession(STREAM_SID);

        assertThat(result.isSuccess()).isTrue();
        String transcript = result.getValue().orElse("");
        assertThat(transcript).contains("first final").contains("second final");
        assertThat(transcript).doesNotContain("interim partial");
    }
}
