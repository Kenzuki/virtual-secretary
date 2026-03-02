package com.worksphere.secretary.telephony.infrastructure.whisper;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.time.Duration;
import java.time.Instant;
import java.util.function.Consumer;

/**
 * Buffers streaming mu-law audio and detects utterance boundaries using silence detection.
 * When an utterance is complete (speech followed by sufficient silence), the buffered audio
 * is flushed via a callback for batch transcription.
 * <p>
 * Thread-safe: all public methods are synchronized.
 */
public class SilenceDetectingAudioBuffer {

    private static final Logger logger = LoggerFactory.getLogger(SilenceDetectingAudioBuffer.class);

    // mu-law decoding table for quick amplitude calculation
    private static final int[] MULAW_DECODE_TABLE = buildMulawDecodeTable();

    private final int silenceThresholdMs;
    private final int minUtteranceDurationMs;
    private final int maxBufferDurationMs;
    private final int silenceAmplitudeThreshold;
    private final Consumer<byte[]> onUtteranceComplete;

    private final ByteArrayOutputStream audioBuffer = new ByteArrayOutputStream();
    private Instant bufferStartTime;
    private Instant lastSpeechTime;
    private boolean hasSpeech;

    public SilenceDetectingAudioBuffer(
            int silenceThresholdMs,
            int minUtteranceDurationMs,
            int maxBufferDurationMs,
            int silenceAmplitudeThreshold,
            Consumer<byte[]> onUtteranceComplete
    ) {
        this.silenceThresholdMs = silenceThresholdMs;
        this.minUtteranceDurationMs = minUtteranceDurationMs;
        this.maxBufferDurationMs = maxBufferDurationMs;
        this.silenceAmplitudeThreshold = silenceAmplitudeThreshold;
        this.onUtteranceComplete = onUtteranceComplete;
        this.hasSpeech = false;
    }

    /**
     * Adds an audio chunk to the buffer and checks for utterance boundaries.
     *
     * @param audioData raw mu-law audio bytes (typically 160 bytes = 20ms at 8kHz)
     * @param timestamp the timestamp of this audio chunk
     */
    public synchronized void addChunk(byte[] audioData, Instant timestamp) {
        if (audioData == null || audioData.length == 0) {
            return;
        }

        // Initialize buffer timing on first chunk
        if (bufferStartTime == null) {
            bufferStartTime = timestamp;
        }

        audioBuffer.write(audioData, 0, audioData.length);

        // Classify chunk as speech or silence
        int avgAmplitude = computeAverageAmplitude(audioData);
        boolean isSpeech = avgAmplitude > silenceAmplitudeThreshold;

        if (isSpeech) {
            hasSpeech = true;
            lastSpeechTime = timestamp;
        }

        // Check for force-flush (max buffer duration exceeded)
        long bufferDurationMs = Duration.between(bufferStartTime, timestamp).toMillis();
        if (bufferDurationMs >= maxBufferDurationMs && hasSpeech) {
            logger.debug("Force-flushing buffer: duration={}ms exceeded max={}ms", bufferDurationMs, maxBufferDurationMs);
            flushAndNotify();
            return;
        }

        // Check for utterance end: silence after speech
        if (hasSpeech && lastSpeechTime != null && !isSpeech) {
            long silenceDurationMs = Duration.between(lastSpeechTime, timestamp).toMillis();
            if (silenceDurationMs >= silenceThresholdMs) {
                // Check minimum utterance duration
                long utteranceDurationMs = Duration.between(bufferStartTime, lastSpeechTime).toMillis();
                if (utteranceDurationMs >= minUtteranceDurationMs) {
                    logger.debug("Utterance detected: duration={}ms, silence={}ms", utteranceDurationMs, silenceDurationMs);
                    flushAndNotify();
                } else {
                    // Too short, discard as noise
                    logger.debug("Discarding short utterance: duration={}ms < min={}ms", utteranceDurationMs, minUtteranceDurationMs);
                    reset();
                }
            }
        }
    }

    /**
     * Force-flushes remaining buffered audio (e.g., on session end).
     *
     * @return remaining audio bytes, or empty array if no data buffered
     */
    public synchronized byte[] flush() {
        byte[] data = audioBuffer.toByteArray();
        reset();
        return data;
    }

    private void flushAndNotify() {
        byte[] data = audioBuffer.toByteArray();
        reset();

        if (data.length > 0 && onUtteranceComplete != null) {
            try {
                onUtteranceComplete.accept(data);
            } catch (Exception e) {
                logger.error("Utterance callback failed; {} bytes of audio lost", data.length, e);
            }
        }
    }

    private void reset() {
        audioBuffer.reset();
        bufferStartTime = null;
        lastSpeechTime = null;
        hasSpeech = false;
    }

    /**
     * Computes average absolute amplitude by decoding mu-law samples to linear 16-bit.
     */
    private int computeAverageAmplitude(byte[] mulawData) {
        if (mulawData.length == 0) return 0;

        long sum = 0;
        for (byte b : mulawData) {
            int decoded = MULAW_DECODE_TABLE[b & 0xFF];
            sum += Math.abs(decoded);
        }
        return (int) (sum / mulawData.length);
    }

    /**
     * Builds a lookup table for mu-law to 16-bit linear PCM decoding.
     */
    private static int[] buildMulawDecodeTable() {
        int[] table = new int[256];
        for (int i = 0; i < 256; i++) {
            int mulaw = ~i & 0xFF;
            int sign = (mulaw & 0x80) != 0 ? -1 : 1;
            int exponent = (mulaw >> 4) & 0x07;
            int mantissa = mulaw & 0x0F;
            int magnitude = ((mantissa << 1) + 33) << (exponent + 2);
            magnitude -= 33;
            table[i] = sign * magnitude;
        }
        return table;
    }
}
