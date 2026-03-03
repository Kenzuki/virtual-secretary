package com.worksphere.secretary.telephony.infrastructure.elevenlabs;

import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.application.AudioBufferManager;
import com.worksphere.secretary.telephony.config.ElevenLabsProperties;
import com.worksphere.secretary.telephony.domain.model.AudioChunk;
import com.worksphere.secretary.telephony.domain.service.TextToSpeechService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * ElevenLabs implementation of TextToSpeechService.
 * Handles WebSocket-based streaming TTS with Redis caching and circuit breaker fallback.
 */
public class ElevenLabsTextToSpeechService implements TextToSpeechService {

    private static final Logger logger = LoggerFactory.getLogger(ElevenLabsTextToSpeechService.class);
    private static final int MAX_TEXT_CHUNK_SIZE = 5000;
    private static final Pattern SENTENCE_BOUNDARY = Pattern.compile("[.!?]\\s+");

    private final ElevenLabsWebSocketClient webSocketClient;
    private final AudioBufferManager audioBufferManager;
    private final ElevenLabsProperties properties;
    private final ElevenLabsCache cache;
    private final ElevenLabsCircuitBreaker circuitBreaker;
    private final ElevenLabsRestClient restClient;

    // Session tracking
    private final ConcurrentHashMap<String, SessionContext> sessions = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, AtomicLong> sequenceCounters = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, List<byte[]>> pendingCacheData = new ConcurrentHashMap<>();

    public ElevenLabsTextToSpeechService(
            ElevenLabsWebSocketClient webSocketClient,
            AudioBufferManager audioBufferManager,
            ElevenLabsProperties properties,
            ElevenLabsCache cache,
            ElevenLabsCircuitBreaker circuitBreaker,
            ElevenLabsRestClient restClient
    ) {
        this.webSocketClient = webSocketClient;
        this.audioBufferManager = audioBufferManager;
        this.properties = properties;
        this.cache = cache;
        this.circuitBreaker = circuitBreaker;
        this.restClient = restClient;
    }

    @Override
    public Result<Void> startSession(String streamSid, UUID callId, String voiceId) {
        logger.info("Starting TTS session: streamSid={}, callId={}, voiceId={}", streamSid, callId, voiceId);

        if (!circuitBreaker.allowRequest(ElevenLabsCircuitBreaker.OperationType.CONNECT)) {
            logger.warn("Circuit breaker is OPEN for CONNECT operations, TTS session degraded");
            // Store session context even if connection fails - will use REST fallback
            sessions.put(streamSid, new SessionContext(voiceId, callId));
            return Result.success(null);
        }

        try {
            CompletableFuture<Void> connectionFuture = webSocketClient.connect(streamSid, voiceId);

            // Wait for connection (with timeout)
            connectionFuture.get(
                    properties.websocket().connectTimeout().toMillis(),
                    java.util.concurrent.TimeUnit.MILLISECONDS
            );

            // Register audio callback
            webSocketClient.onAudioChunk(streamSid, audioData -> handleAudioChunk(streamSid, audioData));

            // Register completion callback — clears the speaking flag when ElevenLabs signals isFinal
            webSocketClient.onSpeakingComplete(streamSid, () -> audioBufferManager.markSpeakingEnd(streamSid));

            sessions.put(streamSid, new SessionContext(voiceId, callId));
            sequenceCounters.put(streamSid, new AtomicLong(0));
            pendingCacheData.put(streamSid, new ArrayList<>());

            circuitBreaker.recordSuccess(ElevenLabsCircuitBreaker.OperationType.CONNECT);
            logger.info("TTS session started successfully: streamSid={}", streamSid);

            return Result.success(null);

        } catch (Exception e) {
            logger.error("Failed to start TTS session: streamSid={}", streamSid, e);
            circuitBreaker.recordFailure(ElevenLabsCircuitBreaker.OperationType.CONNECT);

            // Store session context for REST fallback
            sessions.put(streamSid, new SessionContext(voiceId, callId));
            return Result.failure("Failed to start TTS session: " + e.getMessage());
        }
    }

    @Override
    public Result<Void> synthesizeSpeech(String streamSid, String text) {
        SessionContext session = sessions.get(streamSid);
        if (session == null) {
            return Result.failure("No active TTS session for stream: " + streamSid);
        }

        if (text == null || text.isBlank()) {
            return Result.failure("Text to synthesize cannot be null or empty");
        }

        logger.debug("Synthesizing speech: streamSid={}, textLength={}", streamSid, text.length());

        // Check cache first
        Optional<List<byte[]>> cachedAudio = cache.get(text, session.voiceId(), properties.voiceSettings());
        if (cachedAudio.isPresent()) {
            logger.info("Cache HIT for TTS: streamSid={}, chunks={}", streamSid, cachedAudio.get().size());
            // Flag set before buffering to close the race window in MediaStreamService.handleMedia()
            audioBufferManager.markSpeakingStart(streamSid);
            try {
                bufferCachedAudio(streamSid, cachedAudio.get());
            } finally {
                audioBufferManager.markSpeakingEnd(streamSid);
            }
            return Result.success(null);
        }

        logger.debug("Cache MISS for TTS: streamSid={}", streamSid);

        // Check if we should use REST fallback
        if (!circuitBreaker.allowRequest(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE)) {
            logger.warn("Circuit breaker is OPEN for SYNTHESIZE, using REST fallback");
            return synthesizeViaRest(streamSid, text, session);
        }

        // Chunk long text at sentence boundaries
        List<String> chunks = chunkText(text);

        try {
            // Set speaking flag before sending so hasSpeakingAudio() returns true immediately.
            // The flag is cleared asynchronously when ElevenLabs sends isFinal: true via the
            // completion callback registered in startSession().
            audioBufferManager.markSpeakingStart(streamSid);
            for (String chunk : chunks) {
                webSocketClient.sendText(streamSid, chunk, properties.voiceSettings());
            }

            circuitBreaker.recordSuccess(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE);
            return Result.success(null);

        } catch (Exception e) {
            logger.error("Failed to synthesize speech via WebSocket: streamSid={}", streamSid, e);
            circuitBreaker.recordFailure(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE);

            // Fallback to REST
            return synthesizeViaRest(streamSid, text, session);
        }
    }

    @Override
    public Result<Void> stopSession(String streamSid) {
        logger.info("Stopping TTS session: streamSid={}", streamSid);

        try {
            // Disconnect WebSocket
            webSocketClient.disconnect(streamSid);

            // Cache any pending audio data
            List<byte[]> pendingData = pendingCacheData.remove(streamSid);
            if (pendingData != null && !pendingData.isEmpty()) {
                SessionContext session = sessions.get(streamSid);
                if (session != null) {
                    // Note: We'd need to track what text this corresponds to for caching
                    // For now, skip caching on session stop
                }
            }

            // Cleanup
            sessions.remove(streamSid);
            sequenceCounters.remove(streamSid);

            logger.info("TTS session stopped: streamSid={}", streamSid);
            return Result.success(null);

        } catch (Exception e) {
            logger.error("Error stopping TTS session: streamSid={}", streamSid, e);
            return Result.failure("Failed to stop TTS session: " + e.getMessage());
        }
    }

    @Override
    public void onAudioGenerated(String streamSid, Consumer<byte[]> callback) {
        // This method allows external registration of audio callbacks
        // Currently handled internally via WebSocketClient callback
        logger.debug("External audio callback registered for streamSid={}", streamSid);
    }

    /**
     * Handles audio chunk received from WebSocket.
     */
    private void handleAudioChunk(String streamSid, byte[] audioData) {
        AtomicLong counter = sequenceCounters.get(streamSid);
        if (counter == null) {
            logger.warn("Received audio for unknown stream: {}", streamSid);
            return;
        }

        long sequence = counter.getAndIncrement();
        AudioChunk chunk = new AudioChunk(streamSid, sequence, audioData, Instant.now());

        audioBufferManager.bufferOutgoing(chunk);

        // Accumulate for caching
        List<byte[]> pending = pendingCacheData.get(streamSid);
        if (pending != null) {
            pending.add(audioData);
        }

        if (sequence % 50 == 0) {
            logger.trace("Buffered TTS audio chunk: streamSid={}, seq={}, bytes={}",
                    streamSid, sequence, audioData.length);
        }
    }

    /**
     * Buffers cached audio chunks to the outgoing buffer.
     */
    private void bufferCachedAudio(String streamSid, List<byte[]> chunks) {
        AtomicLong counter = sequenceCounters.computeIfAbsent(streamSid, _ -> new AtomicLong(0));

        for (byte[] audioData : chunks) {
            long sequence = counter.getAndIncrement();
            AudioChunk chunk = new AudioChunk(streamSid, sequence, audioData, Instant.now());
            audioBufferManager.bufferOutgoing(chunk);
        }

        logger.debug("Buffered {} cached audio chunks for streamSid={}", chunks.size(), streamSid);
    }

    /**
     * Synthesizes speech using REST API fallback.
     */
    private Result<Void> synthesizeViaRest(String streamSid, String text, SessionContext session) {
        logger.info("Using REST fallback for TTS: streamSid={}", streamSid);

        try {
            byte[] audioData = restClient.synthesize(text, session.voiceId(), properties.voiceSettings());

            if (audioData == null || audioData.length == 0) {
                return Result.failure("REST TTS synthesis returned no audio data");
            }

            // Buffer the audio; flag wraps the operation to close the race window
            AtomicLong counter = sequenceCounters.computeIfAbsent(streamSid, _ -> new AtomicLong(0));
            long sequence = counter.getAndIncrement();
            audioBufferManager.markSpeakingStart(streamSid);
            try {
                AudioChunk chunk = new AudioChunk(streamSid, sequence, audioData, Instant.now());
                audioBufferManager.bufferOutgoing(chunk);
            } finally {
                audioBufferManager.markSpeakingEnd(streamSid);
            }

            // Cache the result
            cache.put(text, session.voiceId(), properties.voiceSettings(), List.of(audioData));

            logger.info("REST fallback synthesis successful: streamSid={}, bytes={}", streamSid, audioData.length);
            return Result.success(null);

        } catch (Exception e) {
            logger.error("REST fallback synthesis failed: streamSid={}", streamSid, e);
            return Result.failure("REST TTS synthesis failed: " + e.getMessage());
        }
    }

    /**
     * Chunks text at sentence boundaries if it exceeds max size.
     */
    private List<String> chunkText(String text) {
        if (text.length() <= MAX_TEXT_CHUNK_SIZE) {
            return List.of(text);
        }

        List<String> chunks = new ArrayList<>();
        String[] sentences = SENTENCE_BOUNDARY.split(text);

        StringBuilder currentChunk = new StringBuilder();
        for (String sentence : sentences) {
            if (currentChunk.length() + sentence.length() + 2 > MAX_TEXT_CHUNK_SIZE) {
                if (!currentChunk.isEmpty()) {
                    chunks.add(currentChunk.toString().trim());
                    currentChunk = new StringBuilder();
                }
            }
            currentChunk.append(sentence).append(". ");
        }

        if (!currentChunk.isEmpty()) {
            chunks.add(currentChunk.toString().trim());
        }

        logger.debug("Chunked text into {} parts", chunks.size());
        return chunks;
    }

    /**
     * Session context record.
     */
    private record SessionContext(String voiceId, UUID callId) {}
}
