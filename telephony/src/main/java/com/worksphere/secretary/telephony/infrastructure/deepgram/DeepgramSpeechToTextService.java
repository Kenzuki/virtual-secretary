package com.worksphere.secretary.telephony.infrastructure.deepgram;

import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.domain.model.AudioChunk;
import com.worksphere.secretary.telephony.domain.model.TranscriptSegment;
import com.worksphere.secretary.telephony.domain.service.SpeechToTextService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Deepgram implementation of Speech-to-Text service.
 * Manages WebSocket connections and transcript accumulation per stream.
 */
@Service
public class DeepgramSpeechToTextService implements SpeechToTextService {

    private static final Logger logger = LoggerFactory.getLogger(DeepgramSpeechToTextService.class);

    private final DeepgramWebSocketClient webSocketClient;
    private final ConcurrentHashMap<String, TranscriptAccumulator> accumulators = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, UUID> streamToCallId = new ConcurrentHashMap<>();

    public DeepgramSpeechToTextService(DeepgramWebSocketClient webSocketClient) {
        this.webSocketClient = webSocketClient;
    }

    @Override
    public Result<Void> startSession(String streamSid, UUID callId) {
        logger.info("Starting Deepgram STT session for stream={}, callId={}", streamSid, callId);

        try {
            TranscriptAccumulator accumulator = new TranscriptAccumulator();
            accumulators.put(streamSid, accumulator);
            streamToCallId.put(streamSid, callId);

            // Connect to Deepgram asynchronously
            webSocketClient.connect(streamSid)
                    .thenRun(() -> logger.debug("Deepgram session ready for stream={}", streamSid))
                    .exceptionally(ex -> {
                        logger.error("Failed to establish Deepgram session for stream={}", streamSid, ex);
                        accumulators.remove(streamSid);
                        streamToCallId.remove(streamSid);
                        return null;
                    });

            return Result.success(null);

        } catch (Exception e) {
            logger.error("Error starting Deepgram session for stream={}", streamSid, e);
            return Result.failure("Failed to start STT session: " + e.getMessage(), e);
        }
    }

    @Override
    public Result<Void> processAudioChunk(AudioChunk chunk) {
        String streamSid = chunk.streamSid();

        TranscriptAccumulator accumulator = accumulators.get(streamSid);
        if (accumulator == null) {
            logger.warn("No accumulator for stream={}, skipping audio chunk", streamSid);
            return Result.failure("No active STT session for stream: " + streamSid);
        }

        try {
            // Send audio data to Deepgram
            byte[] audioData = chunk.audioData();
            webSocketClient.sendAudio(streamSid, audioData);

            return Result.success(null);

        } catch (Exception e) {
            logger.error("Error processing audio chunk for stream={}", streamSid, e);
            return Result.failure("Failed to process audio chunk: " + e.getMessage(), e);
        }
    }

    @Override
    public Result<String> stopSession(String streamSid) {
        logger.info("Stopping Deepgram STT session for stream={}", streamSid);

        try {
            TranscriptAccumulator accumulator = accumulators.remove(streamSid);
            streamToCallId.remove(streamSid);

            webSocketClient.disconnect(streamSid);

            String finalTranscript = accumulator != null ? accumulator.getFinalTranscript() : "";
            logger.info("Deepgram session stopped for stream={}. Transcript: {} chars",
                    streamSid, finalTranscript.length());

            return Result.success(finalTranscript);

        } catch (Exception e) {
            logger.error("Error stopping Deepgram session for stream={}", streamSid, e);
            return Result.failure("Failed to stop STT session: " + e.getMessage(), e);
        }
    }

    @Override
    public void onTranscriptSegment(String streamSid, Consumer<TranscriptSegment> callback) {
        TranscriptAccumulator accumulator = accumulators.get(streamSid);
        if (accumulator == null) {
            logger.warn("Cannot register callback: no accumulator for stream={}", streamSid);
            return;
        }

        // Register callback with accumulator
        accumulator.registerCallback(callback);

        // Register callback with WebSocket client to receive Deepgram responses
        webSocketClient.onTranscript(streamSid, response -> {
            TranscriptSegment segment = convertToSegment(response, accumulator);
            accumulator.addSegment(segment);
        });
    }

    /**
     * Converts Deepgram response to TranscriptSegment.
     */
    private TranscriptSegment convertToSegment(
            DeepgramTranscriptResponse response,
            TranscriptAccumulator accumulator
    ) {
        String text = response.getTranscript();
        double confidence = response.getConfidence();
        boolean isFinal = response.isFinal();
        long sequenceNumber = accumulator.nextSequence();

        if (isFinal) {
            return TranscriptSegment.finalSegment(text, confidence, sequenceNumber);
        } else {
            return TranscriptSegment.interimSegment(text, confidence, sequenceNumber);
        }
    }

    /**
     * Accumulates transcript segments for a stream session.
     */
    private static class TranscriptAccumulator {
        private final StringBuilder finalTranscript = new StringBuilder();
        private final AtomicLong sequenceCounter = new AtomicLong(0);
        private Consumer<TranscriptSegment> callback;

        public void registerCallback(Consumer<TranscriptSegment> callback) {
            this.callback = callback;
        }

        public void addSegment(TranscriptSegment segment) {
            if (segment.isFinal() && segment.text() != null && !segment.text().isBlank()) {
                finalTranscript.append(segment.text()).append(" ");
            }

            // Notify callback
            if (callback != null) {
                callback.accept(segment);
            }
        }

        public String getFinalTranscript() {
            return finalTranscript.toString().trim();
        }

        public long nextSequence() {
            return sequenceCounter.incrementAndGet();
        }
    }
}
