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
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
@DisplayName("AgentCliStreamingSpeechToTextService - silence detection + EOS")
class AgentCliStreamingSpeechToTextServiceTest {

    @Mock
    private WebSocket mockWebSocket;

    private final List<WebSocket.Listener> capturedListeners = new CopyOnWriteArrayList<>();
    private AgentCliStreamingSpeechToTextService service;

    private static final String STREAM_SID = "MZ-test-stream-123";
    private static final UUID CALL_ID = UUID.randomUUID();

    private static final AgentCliSTTProperties.SilenceDetection SILENCE_DETECTION =
            new AgentCliSTTProperties.SilenceDetection(700, 300, 15000, 200);

    private static final AgentCliSTTProperties DEFAULT_PROPS = new AgentCliSTTProperties(
            "ws://localhost:8765", "pl", Duration.ofSeconds(2), Duration.ofSeconds(5), SILENCE_DETECTION);

    @BeforeEach
    void setUp() {
        lenient().when(mockWebSocket.sendBinary(any(ByteBuffer.class), anyBoolean()))
                .thenReturn(CompletableFuture.completedFuture(mockWebSocket));
        lenient().when(mockWebSocket.sendClose(anyInt(), anyString()))
                .thenReturn(CompletableFuture.completedFuture(mockWebSocket));

        service = buildService(DEFAULT_PROPS);
    }

    private AgentCliStreamingSpeechToTextService buildService(AgentCliSTTProperties props) {
        capturedListeners.clear();
        AgentCliStreamingSpeechToTextService.WebSocketFactory factory = (_, listener) -> {
            capturedListeners.add(listener);
            // Simulate agent-cli sending a final transcript after receiving EOS
            simulateFinalTranscript(listener);
            return CompletableFuture.completedFuture(mockWebSocket);
        };
        return new AgentCliStreamingSpeechToTextService(
                props, new MulawToWavConverter(), new ObjectMapper(), factory);
    }

    private void simulateFinalTranscript(WebSocket.Listener listener) {
        // Will be called when WS connects; we hook into sendBinary to detect EOS
        // For most tests, we simulate the response via the listener directly
    }

    private AgentCliStreamingSpeechToTextService buildServiceWithTranscript(String transcriptText) {
        capturedListeners.clear();
        AgentCliStreamingSpeechToTextService.WebSocketFactory factory = (_, listener) -> {
            capturedListeners.add(listener);
            // When sendBinary is called with EOS, trigger a final transcript
            lenient().when(mockWebSocket.sendBinary(any(ByteBuffer.class), anyBoolean())).thenAnswer(inv -> {
                ByteBuffer buf = inv.getArgument(0);
                byte[] bytes = new byte[buf.remaining()];
                buf.get(bytes);
                if (isEos(bytes)) {
                    // Send final transcript response
                    String json = "{\"type\":\"transcript\",\"text\":\"" + transcriptText + "\",\"is_final\":true}";
                    listener.onText(mockWebSocket, json, true);
                }
                return CompletableFuture.completedFuture(mockWebSocket);
            });
            return CompletableFuture.completedFuture(mockWebSocket);
        };
        return new AgentCliStreamingSpeechToTextService(
                DEFAULT_PROPS, new MulawToWavConverter(), new ObjectMapper(), factory);
    }

    private static boolean isEos(byte[] bytes) {
        return bytes.length == 3 && bytes[0] == 0x45 && bytes[1] == 0x4F && bytes[2] == 0x53;
    }

    // ------------------------------------------------------------------ //
    // 1. Session start
    // ------------------------------------------------------------------ //

    @Test
    @DisplayName("startSession should return success and create buffer")
    void startSession_success() {
        Result<Void> result = service.startSession(STREAM_SID, CALL_ID);

        assertThat(result.isSuccess()).isTrue();
    }

    // ------------------------------------------------------------------ //
    // 2. processAudioChunk buffers audio (does NOT immediately send WS frames)
    // ------------------------------------------------------------------ //

    @Test
    @DisplayName("processAudioChunk should buffer audio without sending WebSocket frames")
    void processAudioChunk_buffersWithoutSendingWs() {
        service.startSession(STREAM_SID, CALL_ID);

        byte[] mulaw = mulawSilence(160);
        AudioChunk chunk = new AudioChunk(STREAM_SID, 1, mulaw, Instant.now());
        Result<Void> result = service.processAudioChunk(chunk);

        assertThat(result.isSuccess()).isTrue();
        // No WebSocket connect or send should happen (audio is buffered, not sent)
        assertThat(capturedListeners).isEmpty();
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
    // 4. EOS signal is exactly {0x45, 0x4F, 0x53}
    // ------------------------------------------------------------------ //

    @Test
    @DisplayName("EOS_SIGNAL should be exactly the 3 bytes: 0x45 0x4F 0x53")
    void eosSignal_correctBytes() {
        assertThat(AgentCliStreamingSpeechToTextService.EOS_SIGNAL)
                .hasSize(3)
                .containsExactly((byte) 0x45, (byte) 0x4F, (byte) 0x53);
    }

    // ------------------------------------------------------------------ //
    // 5. Utterance detection triggers WS connect + audio + EOS + transcript callback
    // ------------------------------------------------------------------ //

    @Test
    @DisplayName("Detected utterance should connect WS, send audio + EOS, and fire transcript callback")
    void utteranceDetected_sendsAudioAndEos_firesCallback() {
        AgentCliStreamingSpeechToTextService svc = buildServiceWithTranscript("Dzień dobry");
        svc.startSession(STREAM_SID, CALL_ID);

        List<TranscriptSegment> received = new ArrayList<>();
        svc.onTranscriptSegment(STREAM_SID, received::add);

        Instant now = Instant.now();

        // Send speech chunks (loud audio) for 400ms (> minUtteranceDurationMs=300)
        for (int i = 0; i < 20; i++) { // 20 * 20ms = 400ms
            svc.processAudioChunk(new AudioChunk(STREAM_SID, i + 1,
                    mulawSpeech(160), now.plusMillis(i * 20L)));
        }

        // Send silence chunks for 800ms (> silenceThresholdMs=700)
        for (int i = 0; i < 40; i++) { // 40 * 20ms = 800ms
            svc.processAudioChunk(new AudioChunk(STREAM_SID, 21 + i,
                    mulawSilence(160), now.plusMillis(400 + i * 20L)));
        }

        // Utterance should have been detected, WS connected, EOS sent, callback fired
        assertThat(capturedListeners).hasSize(1);
        assertThat(received).hasSize(1);
        assertThat(received.getFirst().text()).isEqualTo("Dzień dobry");
        assertThat(received.getFirst().isFinal()).isTrue();
    }

    // ------------------------------------------------------------------ //
    // 6. stopSession flushes remaining audio + sends EOS
    // ------------------------------------------------------------------ //

    @Test
    @DisplayName("stopSession should flush remaining buffered audio and transcribe it")
    void stopSession_flushesRemainingAudio() {
        AgentCliStreamingSpeechToTextService svc = buildServiceWithTranscript("Do widzenia");
        svc.startSession(STREAM_SID, CALL_ID);
        svc.onTranscriptSegment(STREAM_SID, _ -> {});

        Instant now = Instant.now();

        // Send speech chunks but no silence (utterance not complete)
        for (int i = 0; i < 20; i++) {
            svc.processAudioChunk(new AudioChunk(STREAM_SID, i + 1,
                    mulawSpeech(160), now.plusMillis(i * 20L)));
        }

        // Utterance is NOT yet detected (no silence after speech)
        assertThat(capturedListeners).isEmpty();

        // stopSession should flush and transcribe
        Result<String> result = svc.stopSession(STREAM_SID);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).hasValue("Do widzenia");
        assertThat(capturedListeners).hasSize(1); // WS was opened for flush
    }

    // ------------------------------------------------------------------ //
    // 7. stopSession with no audio returns empty transcript
    // ------------------------------------------------------------------ //

    @Test
    @DisplayName("stopSession with no audio should return empty transcript")
    void stopSession_noAudio_returnsEmpty() {
        service.startSession(STREAM_SID, CALL_ID);

        Result<String> result = service.stopSession(STREAM_SID);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).hasValue("");
    }

    // ------------------------------------------------------------------ //
    // 8. stopSession for unknown session returns empty
    // ------------------------------------------------------------------ //

    @Test
    @DisplayName("stopSession for unknown session should return success with empty transcript")
    void stopSession_unknownSession_returnsEmpty() {
        Result<String> result = service.stopSession("no-such-stream");

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).hasValue("");
    }

    // ------------------------------------------------------------------ //
    // 9. Multiple utterances each open a new WebSocket
    // ------------------------------------------------------------------ //

    @Test
    @DisplayName("Multiple utterances should each open a separate WebSocket connection")
    void multipleUtterances_eachOpenNewWebSocket() {
        AgentCliStreamingSpeechToTextService svc = buildServiceWithTranscript("Cześć");
        svc.startSession(STREAM_SID, CALL_ID);

        List<TranscriptSegment> received = new ArrayList<>();
        svc.onTranscriptSegment(STREAM_SID, received::add);

        Instant now = Instant.now();

        // First utterance: speech + silence
        for (int i = 0; i < 20; i++) {
            svc.processAudioChunk(new AudioChunk(STREAM_SID, i + 1,
                    mulawSpeech(160), now.plusMillis(i * 20L)));
        }
        for (int i = 0; i < 40; i++) {
            svc.processAudioChunk(new AudioChunk(STREAM_SID, 21 + i,
                    mulawSilence(160), now.plusMillis(400 + i * 20L)));
        }

        // Second utterance: speech + silence
        Instant now2 = now.plusMillis(2000);
        for (int i = 0; i < 20; i++) {
            svc.processAudioChunk(new AudioChunk(STREAM_SID, 61 + i,
                    mulawSpeech(160), now2.plusMillis(i * 20L)));
        }
        for (int i = 0; i < 40; i++) {
            svc.processAudioChunk(new AudioChunk(STREAM_SID, 81 + i,
                    mulawSilence(160), now2.plusMillis(400 + i * 20L)));
        }

        assertThat(capturedListeners).hasSize(2);
        assertThat(received).hasSize(2);
    }

    // ------------------------------------------------------------------ //
    // 10. Silence-only audio does not trigger transcription
    // ------------------------------------------------------------------ //

    @Test
    @DisplayName("Silence-only audio should not trigger any WebSocket connection or transcription")
    void silenceOnly_noTranscription() {
        service.startSession(STREAM_SID, CALL_ID);

        List<TranscriptSegment> received = new ArrayList<>();
        service.onTranscriptSegment(STREAM_SID, received::add);

        Instant now = Instant.now();
        for (int i = 0; i < 100; i++) {
            service.processAudioChunk(new AudioChunk(STREAM_SID, i + 1,
                    mulawSilence(160), now.plusMillis(i * 20L)));
        }

        assertThat(capturedListeners).isEmpty();
        assertThat(received).isEmpty();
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

    /** Generate mu-law "speech" bytes (values that decode to high amplitude). */
    private static byte[] mulawSpeech(int samples) {
        byte[] data = new byte[samples];
        // 0x00 in mu-law decodes to a large negative value (~-32124), well above threshold
        java.util.Arrays.fill(data, (byte) 0x00);
        return data;
    }
}
