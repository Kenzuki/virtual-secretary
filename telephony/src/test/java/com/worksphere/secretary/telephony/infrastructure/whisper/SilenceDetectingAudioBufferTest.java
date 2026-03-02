package com.worksphere.secretary.telephony.infrastructure.whisper;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

@DisplayName("SilenceDetectingAudioBuffer - Utterance boundary detection")
class SilenceDetectingAudioBufferTest {

    private static final int SILENCE_THRESHOLD_MS = 700;
    private static final int MIN_UTTERANCE_MS = 300;
    private static final int MAX_BUFFER_MS = 15000;
    // mu-law silence (0xFF) decodes to ~99 in linear 16-bit due to codec bias;
    // threshold must be above that to correctly classify silence
    private static final int AMPLITUDE_THRESHOLD = 200;

    // 160 bytes = 20ms at 8kHz mu-law
    private static final int CHUNK_SIZE = 160;
    private static final int CHUNK_DURATION_MS = 20;

    @Test
    @DisplayName("Should trigger callback when silence follows speech")
    void shouldTriggerCallbackOnSilenceAfterSpeech() {
        List<byte[]> flushedUtterances = new ArrayList<>();
        SilenceDetectingAudioBuffer buffer = createBuffer(flushedUtterances::add);

        Instant now = Instant.now();

        // Send 500ms of speech (25 chunks) - exceeds 300ms minimum
        for (int i = 0; i < 25; i++) {
            buffer.addChunk(generateSpeechChunk(), now.plusMillis((long) i * CHUNK_DURATION_MS));
        }

        // Send 700ms+ of silence (36 chunks) - exceeds 700ms threshold
        for (int i = 0; i < 36; i++) {
            buffer.addChunk(generateSilenceChunk(), now.plusMillis(500 + (long) i * CHUNK_DURATION_MS));
        }

        assertThat(flushedUtterances).hasSize(1);
        assertThat(flushedUtterances.getFirst().length).isGreaterThan(0);
    }

    @Test
    @DisplayName("Should not trigger callback for short silence")
    void shouldNotTriggerOnShortSilence() {
        List<byte[]> flushedUtterances = new ArrayList<>();
        SilenceDetectingAudioBuffer buffer = createBuffer(flushedUtterances::add);

        Instant now = Instant.now();

        // Send 500ms of speech
        for (int i = 0; i < 25; i++) {
            buffer.addChunk(generateSpeechChunk(), now.plusMillis((long) i * CHUNK_DURATION_MS));
        }

        // Send only 400ms of silence (below 700ms threshold)
        for (int i = 0; i < 20; i++) {
            buffer.addChunk(generateSilenceChunk(), now.plusMillis(500 + (long) i * CHUNK_DURATION_MS));
        }

        assertThat(flushedUtterances).isEmpty();
    }

    @Test
    @DisplayName("Should discard very short utterances below minimum duration")
    void shouldDiscardShortUtterances() {
        List<byte[]> flushedUtterances = new ArrayList<>();
        SilenceDetectingAudioBuffer buffer = createBuffer(flushedUtterances::add);

        Instant now = Instant.now();

        // Send only 100ms of speech (5 chunks) - below 300ms minimum
        for (int i = 0; i < 5; i++) {
            buffer.addChunk(generateSpeechChunk(), now.plusMillis((long) i * CHUNK_DURATION_MS));
        }

        // Send 800ms of silence to trigger check
        for (int i = 0; i < 40; i++) {
            buffer.addChunk(generateSilenceChunk(), now.plusMillis(100 + (long) i * CHUNK_DURATION_MS));
        }

        // Should discard, not flush
        assertThat(flushedUtterances).isEmpty();
    }

    @Test
    @DisplayName("Should force-flush when max buffer duration exceeded")
    void shouldForceFlushOnMaxDuration() {
        List<byte[]> flushedUtterances = new ArrayList<>();
        SilenceDetectingAudioBuffer buffer = createBuffer(flushedUtterances::add);

        Instant now = Instant.now();

        // Send continuous speech for 16 seconds (exceeds 15s max)
        int chunksFor16Seconds = 16000 / CHUNK_DURATION_MS;
        for (int i = 0; i < chunksFor16Seconds; i++) {
            buffer.addChunk(generateSpeechChunk(), now.plusMillis((long) i * CHUNK_DURATION_MS));
        }

        assertThat(flushedUtterances).hasSize(1);
    }

    @Test
    @DisplayName("flush() should return remaining audio")
    void flushShouldReturnRemainingAudio() {
        AtomicReference<byte[]> flushedData = new AtomicReference<>();
        SilenceDetectingAudioBuffer buffer = createBuffer(flushedData::set);

        Instant now = Instant.now();

        // Send some speech without silence (no callback triggered)
        for (int i = 0; i < 10; i++) {
            buffer.addChunk(generateSpeechChunk(), now.plusMillis((long) i * CHUNK_DURATION_MS));
        }

        // Manual flush
        byte[] remaining = buffer.flush();

        // Should return buffered data
        assertThat(remaining.length).isEqualTo(10 * CHUNK_SIZE);
        // Callback should not have been triggered
        assertThat(flushedData.get()).isNull();
    }

    @Test
    @DisplayName("Should handle silence-only input without triggering callback")
    void shouldHandleSilenceOnly() {
        List<byte[]> flushedUtterances = new ArrayList<>();
        SilenceDetectingAudioBuffer buffer = createBuffer(flushedUtterances::add);

        Instant now = Instant.now();

        // Send only silence
        for (int i = 0; i < 50; i++) {
            buffer.addChunk(generateSilenceChunk(), now.plusMillis((long) i * CHUNK_DURATION_MS));
        }

        assertThat(flushedUtterances).isEmpty();
    }

    @Test
    @DisplayName("Should not propagate callback exception to caller")
    void shouldNotPropagateCallbackException() {
        SilenceDetectingAudioBuffer buffer = createBuffer(_ -> {
            throw new RuntimeException("STT service unavailable");
        });

        Instant now = Instant.now();

        // 500ms speech then 700ms+ silence → triggers flushAndNotify with a throwing callback
        for (int i = 0; i < 25; i++) {
            buffer.addChunk(generateSpeechChunk(), now.plusMillis((long) i * CHUNK_DURATION_MS));
        }

        assertThatCode(() -> {
            for (int i = 0; i < 36; i++) {
                buffer.addChunk(generateSilenceChunk(), now.plusMillis(500 + (long) i * CHUNK_DURATION_MS));
            }
        }).doesNotThrowAnyException();
    }

    private SilenceDetectingAudioBuffer createBuffer(java.util.function.Consumer<byte[]> callback) {
        return new SilenceDetectingAudioBuffer(
                SILENCE_THRESHOLD_MS,
                MIN_UTTERANCE_MS,
                MAX_BUFFER_MS,
                AMPLITUDE_THRESHOLD,
                callback
        );
    }

    /**
     * Generate a mu-law chunk that decodes to high amplitude (speech-like).
     * mu-law 0x00 decodes to a large positive value.
     */
    private byte[] generateSpeechChunk() {
        // High amplitude in mu-law
        return new byte[CHUNK_SIZE];
    }

    /**
     * Generate a mu-law chunk that decodes to near-zero amplitude (silence).
     * mu-law 0xFF decodes to near-zero.
     */
    private byte[] generateSilenceChunk() {
        byte[] chunk = new byte[CHUNK_SIZE];
        Arrays.fill(chunk, (byte) 0xFF);
        return chunk;
    }
}
