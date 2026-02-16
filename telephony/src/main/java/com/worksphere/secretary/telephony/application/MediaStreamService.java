package com.worksphere.secretary.telephony.application;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.domain.model.AudioChunk;
import com.worksphere.secretary.telephony.domain.model.Call;
import com.worksphere.secretary.telephony.domain.model.MediaStreamSession;
import com.worksphere.secretary.telephony.domain.model.StreamMetadata;
import com.worksphere.secretary.telephony.domain.model.StreamStatus;
import com.worksphere.secretary.telephony.repository.CallRepository;
import com.worksphere.secretary.telephony.repository.MediaStreamSessionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Orchestrates media streaming sessions.
 * Manages the lifecycle of WebSocket audio streams and coordinates with audio buffers.
 */
@Service
public class MediaStreamService {

    private static final Logger logger = LoggerFactory.getLogger(MediaStreamService.class);
    private static final Duration STALE_SESSION_TIMEOUT = Duration.ofMinutes(5);

    private final MediaStreamSessionRepository sessionRepository;
    private final AudioBufferManager audioBufferManager;
    private final SpeechProcessingService speechProcessingService;
    private final SpeechSynthesisService speechSynthesisService;
    private final CallRepository callRepository;
    private final VoiceProcessingOrchestrator voiceProcessingOrchestrator;
    private final ConcurrentHashMap<String, MediaStreamSession> activeSessions = new ConcurrentHashMap<>();

    // Mark event tracking: markName -> CompletableFuture for TTS completion detection
    private final ConcurrentHashMap<String, CompletableFuture<Void>> pendingMarks = new ConcurrentHashMap<>();

    // Outgoing audio sequence counters per stream (independent of session entity)
    private final ConcurrentHashMap<String, AtomicLong> outgoingSequenceCounters = new ConcurrentHashMap<>();

    // Streams pending termination after goodbye/escalation
    private final ConcurrentHashMap<String, Boolean> pendingTerminations = new ConcurrentHashMap<>();

    // Callback for sending mark messages through the WebSocket handler
    private volatile MarkSender markSender;

    /**
     * Functional interface for sending Twilio mark messages through the WebSocket.
     */
    @FunctionalInterface
    public interface MarkSender {
        void sendMark(String streamSid, String markName);
    }

    public MediaStreamService(
            MediaStreamSessionRepository sessionRepository,
            AudioBufferManager audioBufferManager,
            SpeechProcessingService speechProcessingService,
            SpeechSynthesisService speechSynthesisService,
            CallRepository callRepository,
            VoiceProcessingOrchestrator voiceProcessingOrchestrator) {
        this.sessionRepository = sessionRepository;
        this.audioBufferManager = audioBufferManager;
        this.speechProcessingService = speechProcessingService;
        this.speechSynthesisService = speechSynthesisService;
        this.callRepository = callRepository;
        this.voiceProcessingOrchestrator = voiceProcessingOrchestrator;
    }

    /**
     * Handles WebSocket connection established event.
     * Creates a new stream session in CONNECTED state.
     *
     * @param streamSid     Twilio stream SID
     * @param callId        Associated call ID
     * @param twilioCallSid Twilio call SID
     * @return The created session
     */
    @Transactional
    public MediaStreamSession handleConnected(String streamSid, UUID callId, String twilioCallSid) {
        MDC.put("streamSid", streamSid);
        MDC.put("callId", callId.toString());

        try {
            logger.info("Creating media stream session for call {}", callId);

            MediaStreamSession session = MediaStreamSession.start(callId, streamSid, twilioCallSid);
            session = sessionRepository.save(session);

            audioBufferManager.createBuffers(streamSid);
            activeSessions.put(streamSid, session);

            logger.info("Media stream session created: {}", session.getId());
            return session;
        } finally {
            MDC.clear();
        }
    }

    /**
     * Handles stream start event with metadata.
     * Transitions the session to ACTIVE state.
     *
     * @param streamSid Twilio stream SID
     * @param metadata  Stream metadata from Twilio
     */
    @Transactional
    public void handleStart(String streamSid, StreamMetadata metadata) {
        MDC.put("streamSid", streamSid);

        try {
            logger.info("Starting media stream with metadata: {}", metadata);

            MediaStreamSession session = getActiveSession(streamSid);
            session.setMetadata(metadata);

            Result<MediaStreamSession> result = session.activate();
            if (result.isFailure()) {
                logger.error("Failed to activate stream: {}", result.getError());
                return;
            }

            sessionRepository.save(session);

            // Initialize STT
            speechProcessingService.initializeForSession(streamSid, session.getCallId());

            // Load call for initialization (needed for TTS and greeting)
            Optional<Call> callOpt = callRepository.findById(session.getCallId());
            if (callOpt.isEmpty()) {
                logger.error("Call not found for initialization: callId={}", session.getCallId());
                return;
            }

            Call call = callOpt.get();

            // Initialize TTS
            TenantId tenantId = new TenantId(call.getTenantId());
            Result<Void> ttsResult = speechSynthesisService.initializeForSession(
                    streamSid,
                    session.getCallId(),
                    tenantId
            );
            if (ttsResult.isFailure()) {
                logger.error("Failed to initialize TTS: {}", ttsResult.getError().orElse("Unknown error"));
            }

            // Initialize Voice Pipeline (Stage 8.3)
            Result<com.worksphere.secretary.conversation.domain.model.Conversation> pipelineResult =
                    voiceProcessingOrchestrator.initializePipeline(streamSid, session.getCallId());
            if (pipelineResult.isFailure()) {
                logger.error("Failed to initialize voice pipeline: {}",
                        pipelineResult.getError().orElse("Unknown error"));
            } else {
                logger.debug("Voice pipeline initialized successfully");

                // Send initial greeting (Stage 10.1 - Phase 1)
                com.worksphere.secretary.conversation.domain.model.Conversation conversation =
                        pipelineResult.getValue().orElseThrow();
                Result<Void> greetingResult = voiceProcessingOrchestrator.sendInitialGreeting(
                        streamSid,
                        call.getTenantId(),
                        conversation.getId()
                );

                if (greetingResult.isFailure()) {
                    logger.error("Failed to send initial greeting: {}",
                            greetingResult.getError().orElse("Unknown error"));
                } else {
                    logger.debug("Initial greeting sent successfully");
                }
            }

            logger.info("Media stream activated");
        } finally {
            MDC.clear();
        }
    }

    /**
     * Handles incoming media chunk from Twilio.
     * Buffers the audio data and updates metrics.
     *
     * @param streamSid      Twilio stream SID
     * @param sequenceNumber Sequence number from Twilio
     * @param base64Audio    Base64-encoded audio data
     */
    @Transactional
    public void handleMedia(String streamSid, long sequenceNumber, String base64Audio) {
        MDC.put("streamSid", streamSid);

        try {
            MediaStreamSession session = getActiveSession(streamSid);

            // Decode and buffer audio chunk
            AudioChunk chunk = AudioChunk.fromBase64(streamSid, sequenceNumber, base64Audio);
            boolean buffered = audioBufferManager.bufferIncoming(chunk);

            if (buffered) {
                session.recordReceivedChunk();
                sessionRepository.save(session);

                if (sequenceNumber % 100 == 0) {
                    logger.debug("Buffered incoming audio chunk: seq={}, size={}", sequenceNumber, chunk.size());
                }

                // Forward to STT service
                var result = speechProcessingService.processAudioChunk(chunk);
                if (result.isFailure()) {
                    logger.warn("STT processing failed for stream {}: {}", streamSid, result.getError());
                }
            }
        } finally {
            MDC.clear();
        }
    }

    /**
     * Queues outgoing audio data to be sent to Twilio.
     *
     * @param streamSid Twilio stream SID
     * @param audioData Raw audio data (mulaw, 8kHz)
     */
    public void queueOutgoingAudio(String streamSid, byte[] audioData) {
        MDC.put("streamSid", streamSid);

        try {
            MediaStreamSession session = activeSessions.get(streamSid);
            if (session == null || !session.getStatus().isActive()) {
                logger.warn("Cannot queue outgoing audio: stream not active");
                return;
            }

            // Create audio chunk with next sequence number from atomic counter
            AtomicLong counter = outgoingSequenceCounters.computeIfAbsent(streamSid, _ -> new AtomicLong(0));
            long sequenceNumber = counter.getAndIncrement();
            AudioChunk chunk = new AudioChunk(streamSid, sequenceNumber, audioData, java.time.Instant.now());

            boolean buffered = audioBufferManager.bufferOutgoing(chunk);
            if (buffered) {
                logger.debug("Queued outgoing audio chunk: seq={}, size={}", sequenceNumber, chunk.size());
            }
        } finally {
            MDC.clear();
        }
    }

    /**
     * Sets the callback for sending mark messages through the WebSocket.
     * Called by the handler layer during initialization.
     *
     * @param markSender The mark sender callback
     */
    public void setMarkSender(MarkSender markSender) {
        this.markSender = markSender;
    }

    /**
     * Registers a pending mark and returns a future that completes when Twilio
     * sends back the corresponding mark event (audio playback completed).
     *
     * @param markName Unique mark name
     * @return CompletableFuture that completes when mark is received
     */
    public CompletableFuture<Void> registerMark(String markName) {
        CompletableFuture<Void> future = new CompletableFuture<>();
        pendingMarks.put(markName, future);
        return future;
    }

    /**
     * Sends a mark message to Twilio and registers a future for it.
     * Combines sending the mark and registering the await in one operation.
     *
     * @param streamSid Stream SID
     * @param markName  Unique mark name
     * @return CompletableFuture that completes when the mark event is received
     */
    public CompletableFuture<Void> sendMarkAndRegister(String streamSid, String markName) {
        CompletableFuture<Void> future = registerMark(markName);

        if (markSender != null) {
            markSender.sendMark(streamSid, markName);
        } else {
            logger.warn("No mark sender registered, mark {} will not be sent", markName);
            future.complete(null); // Complete immediately as fallback
        }

        return future;
    }

    /**
     * Called when a mark event is received from Twilio, indicating that
     * all audio up to this mark has been played to the caller.
     *
     * @param markName The mark name from Twilio
     */
    public void handleMark(String markName) {
        CompletableFuture<Void> future = pendingMarks.remove(markName);
        if (future != null) {
            future.complete(null);
            logger.debug("Mark received and future completed: {}", markName);
        } else {
            logger.debug("Mark received but no pending future: {}", markName);
        }
    }

    /**
     * Awaits a mark event with a timeout fallback.
     * If the mark is not received within the timeout, the future completes exceptionally
     * but the caller can still continue.
     *
     * @param markName  Unique mark name
     * @param timeoutMs Timeout in milliseconds
     * @return true if mark was received, false if timed out
     */
    public boolean awaitMark(String markName, long timeoutMs) {
        CompletableFuture<Void> future = pendingMarks.get(markName);
        if (future == null) {
            logger.warn("No pending mark registered: {}", markName);
            return false;
        }

        try {
            future.get(timeoutMs, TimeUnit.MILLISECONDS);
            return true;
        } catch (Exception e) {
            logger.debug("Mark await timed out or failed: {} ({}ms)", markName, timeoutMs);
            pendingMarks.remove(markName);
            return false;
        }
    }

    /**
     * Records that an outgoing audio chunk was sent to Twilio for a given stream.
     *
     * @param streamSid Twilio stream SID
     */
    public void recordSentChunk(String streamSid) {
        MediaStreamSession session = activeSessions.get(streamSid);
        if (session != null) {
            session.recordSentChunk();
            // Batch persist: save every 100 chunks to avoid excessive DB writes
            if (session.getTotalAudioChunksSent() % 100 == 0) {
                sessionRepository.save(session);
            }
        }
    }

    /**
     * Marks a stream as pending termination (after goodbye/escalation).
     * The WebSocket handler checks this and closes the connection.
     *
     * @param streamSid Twilio stream SID
     */
    public void markPendingTermination(String streamSid) {
        pendingTerminations.put(streamSid, true);
        logger.info("Stream {} marked for pending termination", streamSid);
    }

    /**
     * Checks if a stream is pending termination.
     *
     * @param streamSid Twilio stream SID
     * @return true if the stream should be terminated
     */
    public boolean isPendingTermination(String streamSid) {
        return pendingTerminations.getOrDefault(streamSid, false);
    }

    /**
     * Handles stream stop event.
     * Transitions the session to STOPPED state and cleans up resources.
     *
     * @param streamSid Twilio stream SID
     */
    @Transactional
    public void handleStop(String streamSid) {
        MDC.put("streamSid", streamSid);

        try {
            logger.info("Stopping media stream");

            MediaStreamSession session = activeSessions.remove(streamSid);
            if (session != null) {
                Result<MediaStreamSession> result = session.stop();
                if (result.isSuccess()) {
                    sessionRepository.save(session);
                    logger.info("Media stream stopped: received={}, sent={}",
                            session.getTotalAudioChunksReceived(),
                            session.getTotalAudioChunksSent());
                }
            }

            // Finalize STT
            speechProcessingService.finalizeForSession(streamSid);

            // Finalize TTS
            Result<Void> ttsResult = speechSynthesisService.finalizeForSession(streamSid);
            if (ttsResult.isFailure()) {
                logger.error("Failed to finalize TTS: {}", ttsResult.getError().orElse("Unknown error"));
            }

            // Finalize Voice Pipeline (Stage 8.3)
            voiceProcessingOrchestrator.finalizePipeline(streamSid);

            audioBufferManager.clearBuffers(streamSid);

            // Clean up mark tracking and termination state
            pendingMarks.entrySet().removeIf(e -> e.getKey().startsWith(streamSid));
            outgoingSequenceCounters.remove(streamSid);
            pendingTerminations.remove(streamSid);
        } finally {
            MDC.clear();
        }
    }

    /**
     * Handles stream error.
     * Transitions the session to ERROR state and cleans up resources.
     *
     * @param streamSid Twilio stream SID
     * @param error     Error description
     */
    @Transactional
    public void handleError(String streamSid, String error) {
        MDC.put("streamSid", streamSid);

        try {
            logger.error("Media stream error: {}", error);

            MediaStreamSession session = activeSessions.remove(streamSid);
            if (session != null) {
                session.markAsError();
                sessionRepository.save(session);
            }

            audioBufferManager.clearBuffers(streamSid);

            // Clean up mark tracking and termination state
            pendingMarks.entrySet().removeIf(e -> e.getKey().startsWith(streamSid));
            outgoingSequenceCounters.remove(streamSid);
            pendingTerminations.remove(streamSid);
        } finally {
            MDC.clear();
        }
    }

    /**
     * Gets an active session by stream SID.
     *
     * @param streamSid Twilio stream SID
     * @return The active session
     * @throws IllegalStateException if session not found
     */
    private MediaStreamSession getActiveSession(String streamSid) {
        MediaStreamSession session = activeSessions.get(streamSid);
        if (session == null) {
            throw new IllegalStateException("No active session for stream: " + streamSid);
        }
        return session;
    }

    /**
     * Gets a session by stream SID.
     *
     * @param streamSid Twilio stream SID
     * @return Optional containing the session if found
     */
    public Optional<MediaStreamSession> getSession(String streamSid) {
        return sessionRepository.findByStreamSid(streamSid);
    }

    /**
     * Gets buffer statistics for a stream.
     *
     * @param streamSid Twilio stream SID
     * @return Buffer statistics
     */
    public AudioBufferManager.BufferStats getBufferStats(String streamSid) {
        return audioBufferManager.getStats(streamSid);
    }

    /**
     * Polls for an outgoing audio chunk.
     *
     * @param streamSid Twilio stream SID
     * @return Optional containing the audio chunk if available
     */
    public Optional<AudioChunk> pollOutgoingAudio(String streamSid) {
        return audioBufferManager.pollOutgoing(streamSid);
    }

    /**
     * Scheduled task to clean up stale sessions.
     * Runs every minute and removes sessions that have been active for more than 5 minutes.
     */
    @Scheduled(fixedRate = 60000) // Every 1 minute
    @Transactional
    public void cleanupStaleSessions() {
        LocalDateTime cutoff = LocalDateTime.now().minus(STALE_SESSION_TIMEOUT);

        List<MediaStreamSession> staleSessions = sessionRepository.findByStatus(StreamStatus.ACTIVE)
                .stream()
                .filter(session -> session.getStartedAt().isBefore(cutoff))
                .toList();

        for (MediaStreamSession session : staleSessions) {
            logger.warn("Cleaning up stale session: {}", session.getStreamSid());
            handleError(session.getStreamSid(), "Session timeout");
        }

        if (!staleSessions.isEmpty()) {
            logger.info("Cleaned up {} stale sessions", staleSessions.size());
        }
    }
}
