package com.worksphere.secretary.telephony.infrastructure.whisper;

import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.config.WhisperSTTProperties;
import com.worksphere.secretary.telephony.domain.model.AudioChunk;
import com.worksphere.secretary.telephony.domain.model.TranscriptSegment;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("WhisperSpeechToTextService - Whisper STT integration")
class WhisperSpeechToTextServiceTest {

    @Mock
    private WhisperRestClient whisperClient;

    private WhisperSpeechToTextService service;

    private static final String STREAM_SID = "MZ-test-stream-123";
    private static final UUID CALL_ID = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        MulawToWavConverter converter = new MulawToWavConverter();
        WhisperSTTProperties properties = new WhisperSTTProperties(
                "http://localhost:8090",
                "Systran/faster-whisper-tiny",
                "pl",
                Duration.ofSeconds(30),
                new WhisperSTTProperties.SilenceDetectionConfig(700, 300, 15000, 200)
        );
        service = new WhisperSpeechToTextService(whisperClient, converter, properties);
    }

    @Test
    @DisplayName("startSession should create session state")
    void startSessionShouldCreateState() {
        Result<Void> result = service.startSession(STREAM_SID, CALL_ID);

        assertThat(result.isSuccess()).isTrue();
    }

    @Test
    @DisplayName("processAudioChunk should accept chunks for active session")
    void processAudioChunkShouldAcceptChunks() {
        service.startSession(STREAM_SID, CALL_ID);

        AudioChunk chunk = new AudioChunk(STREAM_SID, 1, generateSpeechChunk(), Instant.now());
        Result<Void> result = service.processAudioChunk(chunk);

        assertThat(result.isSuccess()).isTrue();
    }

    @Test
    @DisplayName("processAudioChunk should fail for unknown session")
    void processAudioChunkShouldFailForUnknownSession() {
        AudioChunk chunk = new AudioChunk("unknown-stream", 1, new byte[160], Instant.now());
        Result<Void> result = service.processAudioChunk(chunk);

        assertThat(result.isSuccess()).isFalse();
    }

    @Test
    @DisplayName("Should invoke callback when utterance is transcribed")
    void shouldInvokeCallbackOnUtteranceComplete() throws InterruptedException {
        when(whisperClient.transcribe(any(byte[].class))).thenReturn("Dzień dobry");

        CountDownLatch latch = new CountDownLatch(1);
        List<TranscriptSegment> segments = new ArrayList<>();

        service.startSession(STREAM_SID, CALL_ID);
        service.onTranscriptSegment(STREAM_SID, segment -> {
            segments.add(segment);
            latch.countDown();
        });

        Instant now = Instant.now();

        // Send 500ms of speech (25 chunks at 20ms each)
        for (int i = 0; i < 25; i++) {
            AudioChunk chunk = new AudioChunk(STREAM_SID, i, generateSpeechChunk(), now.plusMillis((long) i * 20));
            service.processAudioChunk(chunk);
        }

        // Send 800ms of silence to trigger utterance detection
        for (int i = 0; i < 40; i++) {
            AudioChunk chunk = new AudioChunk(STREAM_SID, 25 + i, generateSilenceChunk(), now.plusMillis(500 + (long) i * 20));
            service.processAudioChunk(chunk);
        }

        // Wait for async transcription
        boolean completed = latch.await(5, TimeUnit.SECONDS);

        assertThat(completed).isTrue();
        assertThat(segments).hasSize(1);
        assertThat(segments.getFirst().text()).isEqualTo("Dzień dobry");
        assertThat(segments.getFirst().isFinal()).isTrue();
        assertThat(segments.getFirst().confidence()).isEqualTo(0.85);
    }

    @Test
    @DisplayName("stopSession should flush and return transcript")
    void stopSessionShouldFlushAndReturnTranscript() {
        when(whisperClient.transcribe(any(byte[].class))).thenReturn("Do widzenia");

        service.startSession(STREAM_SID, CALL_ID);

        Instant now = Instant.now();
        // Send some speech
        for (int i = 0; i < 25; i++) {
            AudioChunk chunk = new AudioChunk(STREAM_SID, i, generateSpeechChunk(), now.plusMillis((long) i * 20));
            service.processAudioChunk(chunk);
        }

        // Stop session (should flush remaining)
        Result<String> result = service.stopSession(STREAM_SID);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isPresent().hasValue("Do widzenia");
    }

    @Test
    @DisplayName("Multiple streams should be isolated")
    void multipleStreamsShouldBeIsolated() {
        String stream1 = "stream-1";
        String stream2 = "stream-2";

        service.startSession(stream1, UUID.randomUUID());
        service.startSession(stream2, UUID.randomUUID());

        // Both should accept chunks
        AudioChunk chunk1 = new AudioChunk(stream1, 1, generateSpeechChunk(), Instant.now());
        AudioChunk chunk2 = new AudioChunk(stream2, 1, generateSpeechChunk(), Instant.now());

        assertThat(service.processAudioChunk(chunk1).isSuccess()).isTrue();
        assertThat(service.processAudioChunk(chunk2).isSuccess()).isTrue();

        // Stop one, other should still work
        service.stopSession(stream1);
        assertThat(service.processAudioChunk(chunk2).isSuccess()).isTrue();
    }

    @Test
    @DisplayName("Transcription error should not crash the service")
    void transcriptionErrorShouldNotCrash() throws InterruptedException {
        when(whisperClient.transcribe(any(byte[].class)))
                .thenThrow(new WhisperRestClient.WhisperTranscriptionException("API error", new RuntimeException()));

        service.startSession(STREAM_SID, CALL_ID);
        service.onTranscriptSegment(STREAM_SID, _ -> {});

        Instant now = Instant.now();
        // Send speech + silence to trigger utterance
        for (int i = 0; i < 25; i++) {
            service.processAudioChunk(new AudioChunk(STREAM_SID, i, generateSpeechChunk(), now.plusMillis((long) i * 20)));
        }
        for (int i = 0; i < 40; i++) {
            service.processAudioChunk(new AudioChunk(STREAM_SID, 25 + i, generateSilenceChunk(), now.plusMillis(500 + (long) i * 20)));
        }

        // Wait a bit for async processing
        Thread.sleep(500);

        // Service should still be functional
        Result<String> result = service.stopSession(STREAM_SID);
        assertThat(result.isSuccess()).isTrue();
    }

    private byte[] generateSpeechChunk() {
        byte[] chunk = new byte[160];
        for (int i = 0; i < 160; i++) {
            chunk[i] = 0x00; // High amplitude in mu-law
        }
        return chunk;
    }

    private byte[] generateSilenceChunk() {
        byte[] chunk = new byte[160];
        for (int i = 0; i < 160; i++) {
            chunk[i] = (byte) 0xFF; // Near-zero in mu-law
        }
        return chunk;
    }
}
