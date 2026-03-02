package com.worksphere.secretary.telephony.infrastructure.agentcli;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.config.AgentCliSTTProperties;
import com.worksphere.secretary.telephony.domain.model.AudioChunk;
import com.worksphere.secretary.telephony.domain.model.TranscriptSegment;
import com.worksphere.secretary.telephony.infrastructure.whisper.MulawToWavConverter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("AgentCliStreamingSpeechToTextService - WebSocket streaming STT")
class AgentCliStreamingSpeechToTextServiceTest {

    @Mock
    private WebSocket mockWebSocket;

    private WebSocket.Listener capturedListener;
    private AgentCliStreamingSpeechToTextService service;

    private static final String STREAM_SID = "MZ-test-stream-123";
    private static final UUID CALL_ID = UUID.randomUUID();

    // Default props with short drain timeout for most tests
    private static final AgentCliSTTProperties DEFAULT_PROPS = new AgentCliSTTProperties(
            "ws://localhost:8765", "pl", Duration.ofSeconds(2), Duration.ofSeconds(5));

    @BeforeEach
    void setUp() {
        lenient().when(mockWebSocket.sendBinary(any(ByteBuffer.class), anyBoolean()))
                .thenReturn(CompletableFuture.completedFuture(mockWebSocket));
        lenient().when(mockWebSocket.sendClose(anyInt(), anyString()))
                .thenReturn(CompletableFuture.completedFuture(mockWebSocket));

        service = buildService(DEFAULT_PROPS);
    }

    private AgentCliStreamingSpeechToTextService buildService(AgentCliSTTProperties props) {
        AgentCliStreamingSpeechToTextService.WebSocketFactory factory = (uri, listener) -> {
            capturedListener = listener;
            return CompletableFuture.completedFuture(mockWebSocket);
        };
        return new AgentCliStreamingSpeechToTextService(
                props, new MulawToWavConverter(), new ObjectMapper(), factory);
    }

    // ------------------------------------------------------------------ //
    // 1. Connect success
    // ------------------------------------------------------------------ //

    @Test
    @DisplayName("startSession should return success and store session")
    void startSession_success() {
        Result<Void> result = service.startSession(STREAM_SID, CALL_ID);

        assertThat(result.isSuccess()).isTrue();
        assertThat(capturedListener).isNotNull();
    }

    // ------------------------------------------------------------------ //
    // 2. Audio chunk binary send
    // ------------------------------------------------------------------ //

    @Test
    @DisplayName("processAudioChunk should convert mu-law and send binary frame")
    void processAudioChunk_sendsBinaryPcm16() {
        service.startSession(STREAM_SID, CALL_ID);

        byte[] mulaw = mulawSilence(160);
        AudioChunk chunk = new AudioChunk(STREAM_SID, 1, mulaw, Instant.now());
        Result<Void> result = service.processAudioChunk(chunk);

        assertThat(result.isSuccess()).isTrue();
        // PCM16 at 16kHz = 2x samples x 2 bytes = 160*2*2 = 640 bytes
        verify(mockWebSocket).sendBinary(any(ByteBuffer.class), anyBoolean());
    }

    // ------------------------------------------------------------------ //
    // 3. Unknown session failure
    // ------------------------------------------------------------------ //

    @Test
    @DisplayName("processAudioChunk should return failure when no session started")
    void processAudioChunk_unknownSession_returnsFailure() {
        AudioChunk chunk = new AudioChunk("no-such-stream", 1, mulawSilence(160), Instant.now());

        Result<Void> result = service.processAudioChunk(chunk);

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getError()).isPresent().hasValueSatisfying(e ->
                assertThat(e).contains("no-such-stream"));
    }

    // ------------------------------------------------------------------ //
    // 4. Final transcript callback
    // ------------------------------------------------------------------ //

    @Test
    @DisplayName("onTranscriptSegment callback should be invoked on is_final=true message")
    void finalMessage_firesCallback() {
        service.startSession(STREAM_SID, CALL_ID);

        List<TranscriptSegment> received = new ArrayList<>();
        service.onTranscriptSegment(STREAM_SID, received::add);

        capturedListener.onText(mockWebSocket,
                "{\"type\":\"transcript\",\"text\":\"Dzień dobry\",\"is_final\":true}", true);

        assertThat(received).hasSize(1);
        assertThat(received.getFirst().text()).isEqualTo("Dzień dobry");
        assertThat(received.getFirst().isFinal()).isTrue();
    }

    // ------------------------------------------------------------------ //
    // 5. Interim transcript callback
    // ------------------------------------------------------------------ //

    @Test
    @DisplayName("onTranscriptSegment callback should be invoked on is_final=false message, text not accumulated")
    void interimMessage_firesCallbackButNotAccumulated() {
        service.startSession(STREAM_SID, CALL_ID);

        List<TranscriptSegment> received = new ArrayList<>();
        service.onTranscriptSegment(STREAM_SID, received::add);

        capturedListener.onText(mockWebSocket,
                "{\"type\":\"transcript\",\"text\":\"Dzień\",\"is_final\":false}", true);

        assertThat(received).hasSize(1);
        assertThat(received.getFirst().isFinal()).isFalse();

        // Interim text must NOT be in the final accumulated transcript
        when(mockWebSocket.sendClose(anyInt(), anyString())).thenAnswer(inv -> {
            capturedListener.onClose(mockWebSocket, WebSocket.NORMAL_CLOSURE, "done");
            return CompletableFuture.completedFuture(mockWebSocket);
        });
        Result<String> stopResult = service.stopSession(STREAM_SID);
        assertThat(stopResult.getValue()).hasValue("");
    }

    // ------------------------------------------------------------------ //
    // 6. stopSession — sends close frame and returns accumulated transcript
    // ------------------------------------------------------------------ //

    @Test
    @DisplayName("stopSession should send WS close frame and return accumulated final transcript")
    void stopSession_sendsCloseAndReturnsTranscript() {
        service.startSession(STREAM_SID, CALL_ID);
        service.onTranscriptSegment(STREAM_SID, _ -> {});

        // Inject two final segments
        capturedListener.onText(mockWebSocket,
                "{\"text\":\"Dobry\",\"is_final\":true}", true);
        capturedListener.onText(mockWebSocket,
                "{\"text\":\"wieczór\",\"is_final\":true}", true);

        // sendClose triggers onClose immediately
        when(mockWebSocket.sendClose(anyInt(), anyString())).thenAnswer(inv -> {
            capturedListener.onClose(mockWebSocket, WebSocket.NORMAL_CLOSURE, "done");
            return CompletableFuture.completedFuture(mockWebSocket);
        });

        Result<String> result = service.stopSession(STREAM_SID);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).hasValueSatisfying(t ->
                assertThat(t).contains("Dobry").contains("wieczór"));
        verify(mockWebSocket).sendClose(WebSocket.NORMAL_CLOSURE, "done");
    }

    // ------------------------------------------------------------------ //
    // 7. Drain latch resolved on close
    // ------------------------------------------------------------------ //

    @Test
    @DisplayName("onClose should unblock stopSession drain wait")
    void drainLatch_resolvedOnClose() throws Exception {
        service.startSession(STREAM_SID, CALL_ID);

        capturedListener.onText(mockWebSocket,
                "{\"text\":\"Cześć\",\"is_final\":true}", true);

        ExecutorService executor = Executors.newSingleThreadExecutor();
        Future<Result<String>> future = executor.submit(() -> service.stopSession(STREAM_SID));

        // Simulate server closing the WebSocket after a short delay
        Thread.sleep(50);
        capturedListener.onClose(mockWebSocket, WebSocket.NORMAL_CLOSURE, "done");

        Result<String> result = future.get(3, TimeUnit.SECONDS);
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).hasValueSatisfying(t -> assertThat(t).contains("Cześć"));

        executor.shutdown();
    }

    // ------------------------------------------------------------------ //
    // 8. Drain timeout returns partial transcript
    // ------------------------------------------------------------------ //

    @Test
    @DisplayName("stopSession should return partial transcript when drain times out")
    void stopSession_drainTimeoutReturnsPartialTranscript() {
        // Very short drain timeout — server never closes the socket
        AgentCliSTTProperties shortDrain = new AgentCliSTTProperties(
                "ws://localhost:8765", "pl", Duration.ofMillis(80), Duration.ofSeconds(5));
        AgentCliStreamingSpeechToTextService svc = buildService(shortDrain);

        svc.startSession(STREAM_SID, CALL_ID);
        // Accumulate some transcript via final message
        capturedListener.onText(mockWebSocket, "{\"text\":\"Partial\",\"is_final\":true}", true);

        // sendClose stubs a future but does NOT call onClose — simulates unresponsive server
        when(mockWebSocket.sendClose(anyInt(), anyString()))
                .thenReturn(new CompletableFuture<>());

        Result<String> result = svc.stopSession(STREAM_SID);   // waits ≤80ms then times out

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).hasValue("Partial");
    }

    // ------------------------------------------------------------------ //
    // 9. Error unblocks stopSession
    // ------------------------------------------------------------------ //

    @Test
    @DisplayName("onError should unblock stopSession drain wait")
    void stopSession_errorUnblocks() throws Exception {
        service.startSession(STREAM_SID, CALL_ID);

        try (ExecutorService executor = Executors.newSingleThreadExecutor()) {
            Future<Result<String>> future = executor.submit(() -> service.stopSession(STREAM_SID));

            Thread.sleep(50);
            capturedListener.onError(mockWebSocket, new RuntimeException("simulated error"));

            Result<String> result = future.get(3, TimeUnit.SECONDS);
            // stopSession should complete (with empty transcript, not an error result)
            assertThat(result.isSuccess()).isTrue();
        }
    }

    // ------------------------------------------------------------------ //
    // Helpers
    // ------------------------------------------------------------------ //

    /** Generate mu-law silence bytes (0xFF = near-zero amplitude in mu-law). */
    private static byte[] mulawSilence(int samples) {
        byte[] data = new byte[samples];
        java.util.Arrays.fill(data, (byte) 0xFF);
        return data;
    }
}
