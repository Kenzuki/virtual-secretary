package com.worksphere.secretary.telephony.application;

import com.worksphere.secretary.conversation.application.ConversationApplicationService;
import com.worksphere.secretary.conversation.application.dto.ConversationResponse;
import com.worksphere.secretary.conversation.domain.model.CallerId;
import com.worksphere.secretary.conversation.domain.model.Conversation;
import com.worksphere.secretary.conversation.domain.model.ConversationAction;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.domain.model.Call;
import com.worksphere.secretary.telephony.domain.model.MediaStreamSession;
import com.worksphere.secretary.telephony.repository.CallRepository;
import com.worksphere.secretary.telephony.repository.MediaStreamSessionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Orchestrates the complete voice processing pipeline.
 * <p>
 * This is the main component that connects:
 * Twilio → STT (Deepgram) → LLM (Claude) → TTS (ElevenLabs) → Twilio
 * <p>
 * Responsibilities:
 * - Manages conversation lifecycle for voice calls
 * - Coordinates between STT, conversation orchestrator, and TTS
 * - Handles errors and implements fallback strategies
 * - Tracks latency metrics for each pipeline stage
 * <p>
 * Stage 8.3: Voice Pipeline implementation
 */
@Service
public class VoiceProcessingOrchestrator {

    private static final Logger logger = LoggerFactory.getLogger(VoiceProcessingOrchestrator.class);

    private final ConversationApplicationService conversationService;
    private final SpeechSynthesisService speechSynthesisService;
    private final CallRepository callRepository;
    private final MediaStreamSessionRepository sessionRepository;
    private final VoicePipelineProperties properties;
    private final CallEscalationService callEscalationService;

    // Track active conversations per stream
    private final ConcurrentHashMap<String, UUID> streamToConversationMap = new ConcurrentHashMap<>();

    // Track processing metrics per stream
    private final ConcurrentHashMap<String, VoiceProcessingMetrics> metricsMap = new ConcurrentHashMap<>();

    public VoiceProcessingOrchestrator(
            ConversationApplicationService conversationService,
            SpeechSynthesisService speechSynthesisService,
            CallRepository callRepository,
            MediaStreamSessionRepository sessionRepository,
            VoicePipelineProperties properties,
            CallEscalationService callEscalationService
    ) {
        this.conversationService = conversationService;
        this.speechSynthesisService = speechSynthesisService;
        this.callRepository = callRepository;
        this.sessionRepository = sessionRepository;
        this.properties = properties;
        this.callEscalationService = callEscalationService;
    }

    /**
     * Initializes the voice pipeline for a new call.
     * Creates a conversation and associates it with the stream.
     *
     * @param streamSid Twilio stream SID
     * @param callId    Associated call ID
     * @return Result indicating success or failure
     */
    @Transactional
    public Result<Conversation> initializePipeline(String streamSid, UUID callId) {
        MDC.put("streamSid", streamSid);
        MDC.put("callId", callId.toString());

        try {
            logger.info("Initializing voice pipeline for stream {}, call {}", streamSid, callId);

            // Load call to get tenant and caller info
            Optional<Call> callOpt = callRepository.findById(callId);
            if (callOpt.isEmpty()) {
                logger.error("Call not found: {}", callId);
                return Result.failure("Call not found");
            }

            Call call = callOpt.get();
            UUID tenantId = call.getTenantId();
            CallerId callerId = call.getCallerId();

            // Start a new conversation
            Conversation conversation = conversationService.startConversation(tenantId, callerId);

            // Associate stream with conversation
            streamToConversationMap.put(streamSid, conversation.getId());

            // Initialize metrics tracking
            VoiceProcessingMetrics metrics = new VoiceProcessingMetrics(streamSid, callId);
            metricsMap.put(streamSid, metrics);

            logger.info("Voice pipeline initialized: streamSid={}, conversationId={}",
                    streamSid, conversation.getId());

            return Result.success(conversation);

        } catch (Exception e) {
            logger.error("Failed to initialize voice pipeline for stream {}", streamSid, e);
            return Result.failure("Failed to initialize pipeline: " + e.getMessage());
        } finally {
            MDC.clear();
        }
    }

    /**
     * Processes a final transcript from STT.
     * This is the main pipeline entry point after speech recognition.
     * <p>
     * Flow:
     * 1. Load conversation context
     * 2. Process utterance through conversation orchestrator (LLM)
     * 3. Send response to TTS
     * 4. Track latency metrics
     *
     * @param streamSid  Twilio stream SID
     * @param transcript Final transcript from STT
     * @param confidence STT confidence score
     * @return Result with conversation response or error
     */
    @Transactional
    public Result<ConversationResponse> processTranscript(
            String streamSid,
            String transcript,
            double confidence
    ) {
        MDC.put("streamSid", streamSid);

        Instant pipelineStart = Instant.now();

        try {
            logger.info("Processing transcript for stream {}: '{}'", streamSid, transcript);

            // Get conversation ID for this stream
            UUID conversationId = streamToConversationMap.get(streamSid);
            if (conversationId == null) {
                logger.error("No conversation found for stream {}", streamSid);
                return Result.failure("No active conversation for this stream");
            }

            // Get session to extract tenant ID
            Optional<MediaStreamSession> sessionOpt = sessionRepository.findByStreamSid(streamSid);
            if (sessionOpt.isEmpty()) {
                logger.error("Session not found for stream {}", streamSid);
                return Result.failure("Session not found");
            }

            MediaStreamSession session = sessionOpt.get();
            Optional<Call> callOpt = callRepository.findById(session.getCallId());
            if (callOpt.isEmpty()) {
                logger.error("Call not found for session {}", session.getId());
                return Result.failure("Call not found");
            }

            Call call = callOpt.get();
            UUID tenantId = call.getTenantId();

            // Check STT confidence threshold
            if (confidence < properties.getMinConfidenceThreshold()) {
                logger.warn("Low STT confidence ({}) for stream {}, requesting clarification",
                        confidence, streamSid);
                return handleLowConfidence(streamSid, tenantId, conversationId, transcript);
            }

            // Track metrics
            VoiceProcessingMetrics metrics = metricsMap.get(streamSid);
            if (metrics != null) {
                metrics.recordSTTCompleted(pipelineStart);
            }

            // Process through conversation orchestrator (includes LLM call)
            Instant llmStart = Instant.now();
            Result<ConversationResponse> result = conversationService.processUtteranceWithOrchestration(
                    tenantId,
                    conversationId,
                    transcript
            );

            if (result.isFailure()) {
                logger.error("Conversation processing failed for stream {}: {}",
                        streamSid, result.getError().orElse("Unknown error"));
                return handleProcessingError(streamSid, tenantId, conversationId);
            }

            ConversationResponse response = result.getValue().orElseThrow();

            // Track LLM latency
            if (metrics != null) {
                metrics.recordLLMCompleted(llmStart);
            }

            // Handle escalation request
            if (response.action() == ConversationAction.ESCALATE) {
                logger.info("Escalation requested for stream {}", streamSid);
                return handleEscalation(streamSid, session, call, tenantId, response);
            }

            // Send response to TTS
            Instant ttsStart = Instant.now();
            Result<Void> ttsResult = speechSynthesisService.speak(streamSid, response.responseText());

            if (ttsResult.isFailure()) {
                logger.error("TTS failed for stream {}: {}",
                        streamSid, ttsResult.getError().orElse("Unknown error"));
                return Result.failure("TTS failed: " + ttsResult.getError().orElse("Unknown error"));
            }

            // Track TTS latency
            if (metrics != null) {
                metrics.recordTTSStarted(ttsStart);
            }

            // Calculate total pipeline latency
            Duration totalLatency = Duration.between(pipelineStart, Instant.now());
            if (metrics != null) {
                metrics.recordPipelineCompleted(pipelineStart);
            }

            logger.info("Voice pipeline completed for stream {} in {}ms: action={}, state={}",
                    streamSid, totalLatency.toMillis(), response.action(), response.currentState());

            // Log warning if latency exceeds threshold
            if (totalLatency.toMillis() > properties.getMaxLatencyWarningMs()) {
                logger.warn("Pipeline latency exceeded threshold: {}ms > {}ms",
                        totalLatency.toMillis(), properties.getMaxLatencyWarningMs());
            }

            return Result.success(response);

        } catch (Exception e) {
            logger.error("Voice pipeline processing failed for stream {}", streamSid, e);
            return Result.failure("Pipeline processing failed: " + e.getMessage());
        } finally {
            MDC.clear();
        }
    }

    /**
     * Handles low confidence transcripts by requesting clarification.
     *
     * @param streamSid      Stream SID
     * @param tenantId       Tenant ID
     * @param conversationId Conversation ID
     * @param transcript     Low confidence transcript
     * @return Result with clarification response
     */
    private Result<ConversationResponse> handleLowConfidence(
            String streamSid,
            UUID tenantId,
            UUID conversationId,
            String transcript
    ) {
        logger.debug("Handling low confidence transcript for stream {}", streamSid);

        String clarificationMessage = properties.getLowConfidenceClarificationMessage();

        // Send clarification to TTS
        Result<Void> ttsResult = speechSynthesisService.speak(streamSid, clarificationMessage);

        if (ttsResult.isFailure()) {
            logger.error("Failed to send clarification message: {}",
                    ttsResult.getError().orElse("Unknown error"));
        }

        // Create a response indicating clarification needed
        ConversationResponse response = ConversationResponse.of(
                conversationId,
                clarificationMessage,
                com.worksphere.secretary.conversation.domain.model.ConversationAction.REQUEST_CLARIFICATION,
                com.worksphere.secretary.conversation.domain.model.ConversationState.INFO_QUERY,
                true, // requires clarification
                java.util.Collections.emptyMap(),
                0.0
        );

        return Result.success(response);
    }

    /**
     * Handles processing errors with fallback strategy.
     *
     * @param streamSid      Stream SID
     * @param tenantId       Tenant ID
     * @param conversationId Conversation ID
     * @return Result with error recovery response
     */
    private Result<ConversationResponse> handleProcessingError(
            String streamSid,
            UUID tenantId,
            UUID conversationId
    ) {
        logger.debug("Handling processing error for stream {}", streamSid);

        String errorMessage = properties.getProcessingErrorMessage();

        // Attempt to send error message to TTS
        Result<Void> ttsResult = speechSynthesisService.speak(streamSid, errorMessage);

        if (ttsResult.isFailure()) {
            logger.error("Failed to send error message via TTS: {}",
                    ttsResult.getError().orElse("Unknown error"));
        }

        // Create error response
        ConversationResponse response = ConversationResponse.of(
                conversationId,
                errorMessage,
                com.worksphere.secretary.conversation.domain.model.ConversationAction.ESCALATE,
                com.worksphere.secretary.conversation.domain.model.ConversationState.ESCALATION,
                false,
                java.util.Collections.emptyMap(),
                0.0
        );

        return Result.success(response);
    }

    /**
     * Finalizes the voice pipeline when a call ends.
     * Cleans up conversation mapping and exports metrics.
     *
     * @param streamSid Twilio stream SID
     */
    public void finalizePipeline(String streamSid) {
        MDC.put("streamSid", streamSid);

        try {
            logger.info("Finalizing voice pipeline for stream {}", streamSid);

            UUID conversationId = streamToConversationMap.remove(streamSid);
            if (conversationId != null) {
                logger.debug("Removed conversation mapping for stream {}", streamSid);
            }

            VoiceProcessingMetrics metrics = metricsMap.remove(streamSid);
            if (metrics != null) {
                logger.info("Voice pipeline metrics for stream {}: {}", streamSid, metrics.getSummary());
            }

        } finally {
            MDC.clear();
        }
    }

    /**
     * Handles escalation to human agent.
     * <p>
     * Flow:
     * 1. Speak farewell message to caller
     * 2. Wait for TTS to complete
     * 3. Execute escalation through CallEscalationService
     *
     * @param streamSid Stream SID
     * @param session Media stream session
     * @param call Current call
     * @param tenantId Tenant ID
     * @param response Conversation response with escalation action
     * @return Result with conversation response
     */
    private Result<ConversationResponse> handleEscalation(
            String streamSid,
            MediaStreamSession session,
            Call call,
            UUID tenantId,
            ConversationResponse response
    ) {
        logger.info("Handling escalation for stream {}, call {}", streamSid, call.getId());

        try {
            // 1. Speak farewell message (from LLM response)
            String farewellMessage = response.responseText();
            if (farewellMessage == null || farewellMessage.isBlank()) {
                farewellMessage = "Rozumiem. Łączę z naszym pracownikiem. Proszę czekać.";
            }

            Result<Void> ttsResult = speechSynthesisService.speak(streamSid, farewellMessage);

            if (ttsResult.isFailure()) {
                logger.error("Failed to speak farewell message: {}",
                        ttsResult.getError().orElse("Unknown error"));
                // Continue with escalation anyway
            }

            // 2. Wait for TTS to complete (approximate duration)
            // TTS takes roughly 2-3 seconds for typical farewell messages
            try {
                Thread.sleep(2500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                logger.warn("Interrupted while waiting for TTS completion", e);
            }

            // 3. Execute escalation
            // Pass accumulated slots as context metadata
            Map<String, Object> context = new HashMap<>(response.accumulatedSlots());
            Result<Void> escalationResult = callEscalationService.executeEscalation(
                    call.getId(),
                    tenantId,
                    context
            );

            if (escalationResult.isFailure()) {
                logger.error("Escalation failed for call {}: {}",
                        call.getId(), escalationResult.getError().orElse("Unknown error"));
                return Result.failure("Escalation failed: " + escalationResult.getError().orElse("Unknown error"));
            }

            logger.info("Escalation executed successfully for call {}", call.getId());
            return Result.success(response);

        } catch (Exception e) {
            logger.error("Failed to handle escalation for stream {}", streamSid, e);
            return Result.failure("Escalation handling failed: " + e.getMessage());
        }
    }

    /**
     * Gets the conversation ID associated with a stream.
     *
     * @param streamSid Stream SID
     * @return Optional containing conversation ID if found
     */
    public Optional<UUID> getConversationId(String streamSid) {
        return Optional.ofNullable(streamToConversationMap.get(streamSid));
    }

    /**
     * Gets processing metrics for a stream.
     *
     * @param streamSid Stream SID
     * @return Optional containing metrics if found
     */
    public Optional<VoiceProcessingMetrics> getMetrics(String streamSid) {
        return Optional.ofNullable(metricsMap.get(streamSid));
    }
}
