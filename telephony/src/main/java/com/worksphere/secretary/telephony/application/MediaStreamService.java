package com.worksphere.secretary.telephony.application;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.domain.event.StreamStartedEvent;
import com.worksphere.secretary.telephony.domain.event.StreamStoppedEvent;
import com.worksphere.secretary.telephony.domain.event.StreamTerminationRequestedEvent;
import com.worksphere.secretary.telephony.domain.event.TwilioMarkSendRequestedEvent;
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
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Orchestrates media streaming sessions.
 * Manages the lifecycle of WebSocket audio streams and coordinates with audio buffers.
 */
@Service
public class MediaStreamService {

    private static final Logger logger = LoggerFactory.getLogger(MediaStreamService.class);

    private final Duration staleSessionTimeout;
    private final int chunkPersistenceBatchSize;
    private final MediaStreamSessionRepository sessionRepository;
    private final AudioBufferManager audioBufferManager;
    private final SpeechProcessingService speechProcessingService;
    private final SpeechSynthesisService speechSynthesisService;
    private final CallRepository callRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final TwilioMarkTracker twilioMarkTracker;
    private final ConcurrentHashMap<String, MediaStreamSession> activeSessions = new ConcurrentHashMap<>();

    // Outgoing audio sequence counters per stream (independent of session entity)
    private final ConcurrentHashMap<String, AtomicLong> outgoingSequenceCounters = new ConcurrentHashMap<>();

    // Streams pending termination after goodbye/escalation
    private final ConcurrentHashMap<String, Boolean> pendingTerminations = new ConcurrentHashMap<>();

    private final TransactionTemplate transactionTemplate;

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
            ApplicationEventPublisher eventPublisher,
            TwilioMarkTracker twilioMarkTracker,
            VoicePipelineProperties voicePipelineProperties,
            TransactionTemplate transactionTemplate) {
        this.staleSessionTimeout = Duration.ofMinutes(voicePipelineProperties.staleSessionTimeoutMinutes());
        this.chunkPersistenceBatchSize = voicePipelineProperties.chunkPersistenceBatchSize();
        this.sessionRepository = sessionRepository;
        this.audioBufferManager = audioBufferManager;
        this.speechProcessingService = speechProcessingService;
        this.speechSynthesisService = speechSynthesisService;
        this.callRepository = callRepository;
        this.eventPublisher = eventPublisher;
        this.twilioMarkTracker = twilioMarkTracker;
        this.transactionTemplate = transactionTemplate;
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
     * @return Result indicating success or failure
     */
    @Transactional
    public Result<Void> handleStart(String streamSid, StreamMetadata metadata) {
        MDC.put("streamSid", streamSid);

        try {
            logger.info("Starting media stream with metadata: {}", metadata);

            Optional<MediaStreamSession> sessionOpt = getActiveSession(streamSid);
            if (sessionOpt.isEmpty()) {
                logger.error("No active session for stream: {}", streamSid);
                return Result.failure("No active session for stream: " + streamSid);
            }
            MediaStreamSession session = sessionOpt.get();
            session.setMetadata(metadata);

            Result<MediaStreamSession> result = session.activate();
            if (result.isFailure()) {
                logger.error("Failed to activate stream: {}", result.getError());
                return Result.failure("Failed to activate stream: " + result.getError().orElse("Unknown"));
            }

            sessionRepository.save(session);

            // Initialize STT
            Result<Void> sttResult = speechProcessingService.initializeForSession(streamSid, session.getCallId());
            if (sttResult.isFailure()) {
                logger.error("Failed to initialize STT: {}", sttResult.getError().orElse("Unknown error"));
            }

            // Load call for initialization (needed for TTS and greeting)
            Optional<Call> callOpt = callRepository.findById(session.getCallId());
            if (callOpt.isEmpty()) {
                logger.error("Call not found for initialization: callId={}", session.getCallId());
                return Result.failure("Call not found for initialization: " + session.getCallId());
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

            // Initialize Voice Pipeline and send greeting via event (Stage 8.3, Stage 10.1 Phase 1)
            eventPublisher.publishEvent(new StreamStartedEvent(streamSid, session.getCallId(), call.getTenantId()));

            logger.info("Media stream activated");
            return Result.success(null);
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
    public void handleMedia(String streamSid, long sequenceNumber, String base64Audio) {
        MDC.put("streamSid", streamSid);

        try {
            // Do not buffer or process incoming audio while TTS is playing.
            // Twilio keeps sending audio at a constant rate regardless of direction;
            // accepting it during playback would fill the incoming buffer (1000-chunk cap)
            // and produce hundreds of "buffer full" drop warnings.
            if (audioBufferManager.hasSpeakingAudio(streamSid)) {
                return;
            }

            Optional<MediaStreamSession> sessionOpt = getActiveSession(streamSid);
            if (sessionOpt.isEmpty()) {
                logger.warn("No active session for stream: {}", streamSid);
                return;
            }
            MediaStreamSession session = sessionOpt.get();

            // Decode and forward audio chunk directly to STT
            AudioChunk chunk = AudioChunk.fromBase64(streamSid, sequenceNumber, base64Audio);

            session.recordReceivedChunk();
            // Batch persist: save every N chunks to avoid excessive DB writes (mirrors recordSentChunk)
            if (session.getTotalAudioChunksReceived() % chunkPersistenceBatchSize == 0) {
                sessionRepository.save(session);
            }

            if (sequenceNumber % 100 == 0) {
                logger.debug("Processing incoming audio chunk: seq={}, size={}", sequenceNumber, chunk.size());
            }

            // Forward to STT service
            var result = speechProcessingService.processAudioChunk(chunk);
            if (result.isFailure()) {
                logger.warn("STT processing failed for stream {}: {}", streamSid, result.getError());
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
     * Called when a mark event is received from Twilio, indicating that
     * all audio up to this mark has been played to the caller.
     *
     * @param markName The mark name from Twilio
     */
    public void handleMark(String markName) {
        twilioMarkTracker.resolveMark(markName);
        logger.debug("Mark received and resolved: {}", markName);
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
            // Batch persist: save every N chunks to avoid excessive DB writes
            if (session.getTotalAudioChunksSent() % chunkPersistenceBatchSize == 0) {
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
     * @return Result indicating success (cleanup is best-effort)
     */
    @Transactional
    public Result<Void> handleStop(String streamSid) {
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
            Result<Void> sttResult = speechProcessingService.finalizeForSession(streamSid);
            if (sttResult.isFailure()) {
                logger.error("Failed to finalize STT: {}", sttResult.getError().orElse("Unknown error"));
            }

            // Finalize TTS
            Result<Void> ttsResult = speechSynthesisService.finalizeForSession(streamSid);
            if (ttsResult.isFailure()) {
                logger.error("Failed to finalize TTS: {}", ttsResult.getError().orElse("Unknown error"));
            }

            // Finalize Voice Pipeline via event (Stage 8.3)
            eventPublisher.publishEvent(new StreamStoppedEvent(streamSid));

            audioBufferManager.clearBuffers(streamSid);

            // Clean up mark tracking and termination state
            twilioMarkTracker.cleanupForStream(streamSid);
            outgoingSequenceCounters.remove(streamSid);
            pendingTerminations.remove(streamSid);
            return Result.success(null);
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
     * @return Result indicating success (cleanup is best-effort)
     */
    @Transactional
    public Result<Void> handleError(String streamSid, String error) {
        MDC.put("streamSid", streamSid);

        try {
            logger.error("Media stream error: {}", error);

            MediaStreamSession session = activeSessions.remove(streamSid);
            if (session != null) {
                session.markAsError();
                sessionRepository.save(session);
            }

            cleanupSessionResources(streamSid);
            return Result.success(null);
        } finally {
            MDC.clear();
        }
    }

    private void cleanupSessionResources(String streamSid) {
        audioBufferManager.clearBuffers(streamSid);
        twilioMarkTracker.cleanupForStream(streamSid);
        outgoingSequenceCounters.remove(streamSid);
        pendingTerminations.remove(streamSid);
    }

    /**
     * Gets an active session by stream SID.
     *
     * @param streamSid Twilio stream SID
     * @return Optional containing the active session, empty if not found
     */
    private Optional<MediaStreamSession> getActiveSession(String streamSid) {
        return Optional.ofNullable(activeSessions.get(streamSid));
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
     * Handles stream termination request published by VoiceProcessingOrchestrator.
     * Marks the stream as pending termination so the WebSocket handler can close it.
     *
     * @param event StreamTerminationRequestedEvent with the stream SID
     */
    @EventListener
    public void onStreamTerminationRequested(StreamTerminationRequestedEvent event) {
        markPendingTermination(event.getStreamSid());
    }

    /**
     * Handles mark send request published by VoiceProcessingOrchestrator.
     * Sends the mark message through the WebSocket, or resolves it immediately if no sender.
     *
     * @param event TwilioMarkSendRequestedEvent with stream SID and mark name
     */
    @EventListener
    public void onTwilioMarkSendRequested(TwilioMarkSendRequestedEvent event) {
        if (markSender != null) {
            markSender.sendMark(event.getStreamSid(), event.getMarkName());
        } else {
            logger.warn("No mark sender registered, resolving mark {} immediately", event.getMarkName());
            twilioMarkTracker.resolveMark(event.getMarkName());
        }
    }

    /**
     * Scheduled task to clean up stale sessions.
     * Runs every minute and removes sessions that have been active beyond the configured timeout.
     * Each session is cleaned up in its own independent transaction so a single failure
     * does not roll back the entire batch.
     */
    @Scheduled(fixedRate = 60000) // Every 1 minute
    public void cleanupStaleSessions() {
        LocalDateTime cutoff = LocalDateTime.now().minus(staleSessionTimeout);

        List<String> staleStreamSids = transactionTemplate.execute(_ ->
                sessionRepository.findByStatus(StreamStatus.ACTIVE)
                        .stream()
                        .filter(s -> s.getStartedAt().isBefore(cutoff))
                        .map(MediaStreamSession::getStreamSid)
                        .toList());

        if (staleStreamSids == null || staleStreamSids.isEmpty()) return;

        int cleaned = 0;
        for (String streamSid : staleStreamSids) {
            try {
                logger.warn("Cleaning up stale session: {}", streamSid);
                transactionTemplate.execute(_ -> {
                    MediaStreamSession session = activeSessions.remove(streamSid);
                    if (session != null) {
                        session.markAsError();
                        sessionRepository.save(session);
                    }
                    return null;
                });
                cleanupSessionResources(streamSid);
                cleaned++;
            } catch (Exception e) {
                logger.error("Failed to clean up stale session {}: {}", streamSid, e.getMessage(), e);
            }
        }

        if (cleaned > 0) {
            logger.info("Cleaned up {} stale sessions", cleaned);
        }
    }
}
