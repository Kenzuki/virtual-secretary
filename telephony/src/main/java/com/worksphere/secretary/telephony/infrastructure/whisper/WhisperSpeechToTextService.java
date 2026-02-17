package com.worksphere.secretary.telephony.infrastructure.whisper;

import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.config.WhisperSTTProperties;
import com.worksphere.secretary.telephony.domain.model.AudioChunk;
import com.worksphere.secretary.telephony.domain.model.TranscriptSegment;
import com.worksphere.secretary.telephony.domain.service.SpeechToTextService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Whisper (Speaches / faster-whisper) implementation of Speech-to-Text service.
 * Uses silence detection to segment streaming audio into utterances,
 * then batch-transcribes each utterance via REST API.
 */
public class WhisperSpeechToTextService implements SpeechToTextService {

    private static final Logger logger = LoggerFactory.getLogger(WhisperSpeechToTextService.class);

    private static final double DEFAULT_CONFIDENCE = 0.85;

    private final WhisperRestClient whisperClient;
    private final MulawToWavConverter mulawToWavConverter;
    private final WhisperSTTProperties properties;

    private final ConcurrentHashMap<String, StreamSession> sessions = new ConcurrentHashMap<>();

    public WhisperSpeechToTextService(
            WhisperRestClient whisperClient,
            MulawToWavConverter mulawToWavConverter,
            WhisperSTTProperties properties
    ) {
        this.whisperClient = whisperClient;
        this.mulawToWavConverter = mulawToWavConverter;
        this.properties = properties;
    }

    @Override
    public Result<Void> startSession(String streamSid, UUID callId) {
        logger.info("Starting Whisper STT session for stream={}, callId={}", streamSid, callId);

        try {
            var silenceConfig = properties.silenceDetection();
            StreamSession session = new StreamSession(callId);

            session.buffer = new SilenceDetectingAudioBuffer(
                    silenceConfig.silenceThresholdMs(),
                    silenceConfig.minUtteranceDurationMs(),
                    silenceConfig.maxBufferDurationMs(),
                    silenceConfig.silenceAmplitudeThreshold(),
                    mulawBytes -> handleUtteranceComplete(streamSid, mulawBytes)
            );

            sessions.put(streamSid, session);
            return Result.success(null);

        } catch (Exception e) {
            logger.error("Error starting Whisper session for stream={}", streamSid, e);
            return Result.failure("Failed to start Whisper STT session: " + e.getMessage(), e);
        }
    }

    @Override
    public Result<Void> processAudioChunk(AudioChunk chunk) {
        String streamSid = chunk.streamSid();
        StreamSession session = sessions.get(streamSid);

        if (session == null) {
            logger.warn("No Whisper session for stream={}, skipping audio chunk", streamSid);
            return Result.failure("No active STT session for stream: " + streamSid);
        }

        try {
            session.buffer.addChunk(chunk.audioData(), chunk.timestamp());
            return Result.success(null);
        } catch (Exception e) {
            logger.error("Error processing audio chunk for stream={}", streamSid, e);
            return Result.failure("Failed to process audio chunk: " + e.getMessage(), e);
        }
    }

    @Override
    public Result<String> stopSession(String streamSid) {
        logger.info("Stopping Whisper STT session for stream={}", streamSid);

        try {
            StreamSession session = sessions.remove(streamSid);
            if (session == null) {
                return Result.success("");
            }

            // Flush remaining audio
            byte[] remaining = session.buffer.flush();
            if (remaining != null && remaining.length > 0) {
                transcribeAndNotify(streamSid, session, remaining);
            }

            String finalTranscript = session.transcript.toString().trim();
            logger.info("Whisper session stopped for stream={}. Transcript: {} chars",
                    streamSid, finalTranscript.length());

            return Result.success(finalTranscript);

        } catch (Exception e) {
            logger.error("Error stopping Whisper session for stream={}", streamSid, e);
            return Result.failure("Failed to stop STT session: " + e.getMessage(), e);
        }
    }

    @Override
    public void onTranscriptSegment(String streamSid, Consumer<TranscriptSegment> callback) {
        StreamSession session = sessions.get(streamSid);
        if (session == null) {
            logger.warn("Cannot register callback: no Whisper session for stream={}", streamSid);
            return;
        }
        session.callback = callback;
    }

    private void handleUtteranceComplete(String streamSid, byte[] mulawBytes) {
        StreamSession session = sessions.get(streamSid);
        if (session == null) {
            logger.warn("Session gone for stream={}, discarding utterance", streamSid);
            return;
        }

        // Run transcription async to not block audio thread
        CompletableFuture.runAsync(() -> transcribeAndNotify(streamSid, session, mulawBytes))
                .exceptionally(ex -> {
                    logger.error("Async transcription failed for stream={}", streamSid, ex);
                    return null;
                });
    }

    private void transcribeAndNotify(String streamSid, StreamSession session, byte[] mulawBytes) {
        try {
            // Convert mu-law to WAV
            byte[] wavBytes = mulawToWavConverter.mulawToWav(mulawBytes);

            // Transcribe
            String text = whisperClient.transcribe(wavBytes);

            if (text != null && !text.isBlank()) {
                long seqNum = session.sequenceCounter.incrementAndGet();
                TranscriptSegment segment = TranscriptSegment.finalSegment(text, DEFAULT_CONFIDENCE, seqNum);

                // Accumulate transcript
                session.transcript.append(text).append(" ");

                // Notify callback
                if (session.callback != null) {
                    session.callback.accept(segment);
                }
            }

        } catch (Exception e) {
            logger.error("Transcription error for stream={}: {}", streamSid, e.getMessage(), e);
        }
    }

    /**
     * Per-stream session state.
     */
    private static class StreamSession {
        final UUID callId;
        SilenceDetectingAudioBuffer buffer;
        Consumer<TranscriptSegment> callback;
        final StringBuilder transcript = new StringBuilder();
        final AtomicLong sequenceCounter = new AtomicLong(0);

        StreamSession(UUID callId) {
            this.callId = callId;
        }
    }
}
