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
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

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
    private final TwilioTTSFallbackService twilioTTSFallbackService;
    private final CallRepository callRepository;
    private final MediaStreamSessionRepository sessionRepository;
    private final VoicePipelineProperties properties;
    private final CallEscalationService callEscalationService;
    private final MediaStreamService mediaStreamService;

    // Track active conversations per stream
    private final ConcurrentHashMap<String, UUID> streamToConversationMap = new ConcurrentHashMap<>();

    // Track processing metrics per stream
    private final ConcurrentHashMap<String, VoiceProcessingMetrics> metricsMap = new ConcurrentHashMap<>();

    // Track errors per stream for auto-escalation
    private final ConcurrentHashMap<String, ErrorTracker> errorTrackers = new ConcurrentHashMap<>();

    // Track last user utterance time per stream for silence detection (Stage 10.1 - Phase 5)
    private final ConcurrentHashMap<String, Instant> lastUserUtteranceTime = new ConcurrentHashMap<>();

    // Track if silence prompt was already sent per stream (Stage 10.1 - Phase 5)
    private final ConcurrentHashMap<String, Boolean> silencePromptSent = new ConcurrentHashMap<>();

    // Counter for generating unique mark names
    private final AtomicLong markCounter = new AtomicLong(0);

    /**
     * Tracks errors per stream for implementing auto-escalation on repeated failures.
     * Stage 10.1 - Phase 4: Added degradation level tracking.
     */
    private static class ErrorTracker {
        int consecutiveSTTErrors = 0;
        int consecutiveLLMErrors = 0;
        int consecutiveActionErrors = 0;
        int consecutiveTTSErrors = 0;
        int totalErrors = 0;
        int ttsFallbackCount = 0;
        DegradationLevel currentLevel = DegradationLevel.NORMAL;
        boolean hasOfferedEscalation = false;
        boolean hasEscalated = false;

        void recordSTTError() {
            consecutiveSTTErrors++;
            totalErrors++;
            updateDegradationLevel();
        }

        void recordLLMError() {
            consecutiveLLMErrors++;
            totalErrors++;
            updateDegradationLevel();
        }

        void recordActionError() {
            consecutiveActionErrors++;
            totalErrors++;
            updateDegradationLevel();
        }

        void recordTTSError() {
            consecutiveTTSErrors++;
            totalErrors++;
            updateDegradationLevel();
        }

        void recordTTSFallback() {
            ttsFallbackCount++;
            if (currentLevel == DegradationLevel.NORMAL) {
                currentLevel = DegradationLevel.MINOR;
            }
        }

        void resetConsecutiveErrors() {
            consecutiveSTTErrors = 0;
            consecutiveLLMErrors = 0;
            consecutiveActionErrors = 0;
            consecutiveTTSErrors = 0;
        }

        int getMaxConsecutiveErrors() {
            return Math.max(
                Math.max(consecutiveSTTErrors, consecutiveLLMErrors),
                Math.max(consecutiveActionErrors, consecutiveTTSErrors)
            );
        }

        boolean shouldEscalate(int threshold) {
            return getMaxConsecutiveErrors() > threshold;
        }

        /**
         * Updates degradation level based on current error counts.
         * Stage 10.1 - Phase 4: Graceful Degradation
         * <p>
         * Degradation strategy:
         * - CRITICAL: 3+ consecutive errors of any type
         * - STT errors: no special "faster" threshold (all errors treated equally)
         * - MODERATE: 2 consecutive errors (proactive escalation offer)
         * - MINOR: 1 error or TTS fallback active
         */
        private void updateDegradationLevel() {
            int maxErrors = getMaxConsecutiveErrors();

            // Critical: 3+ consecutive errors of any type
            if (maxErrors >= 3) {
                currentLevel = DegradationLevel.CRITICAL;
            }
            // Moderate: 2 consecutive errors or many total errors
            else if (maxErrors >= 2 || totalErrors > 5) {
                currentLevel = DegradationLevel.MODERATE;
            }
            // Minor: Using TTS fallback or 1 error
            else if (ttsFallbackCount > 0 || maxErrors > 0) {
                currentLevel = DegradationLevel.MINOR;
            }
            // Normal: No errors
            else {
                currentLevel = DegradationLevel.NORMAL;
            }
        }

        DegradationLevel getDegradationLevel() {
            return currentLevel;
        }

        boolean shouldOfferEscalation() {
            return currentLevel.isAtLeast(DegradationLevel.MODERATE);
        }

        boolean shouldForceEscalation() {
            return currentLevel == DegradationLevel.CRITICAL;
        }
    }

    public VoiceProcessingOrchestrator(
            ConversationApplicationService conversationService,
            SpeechSynthesisService speechSynthesisService,
            TwilioTTSFallbackService twilioTTSFallbackService,
            CallRepository callRepository,
            MediaStreamSessionRepository sessionRepository,
            VoicePipelineProperties properties,
            CallEscalationService callEscalationService,
            @Lazy MediaStreamService mediaStreamService
    ) {
        this.conversationService = conversationService;
        this.speechSynthesisService = speechSynthesisService;
        this.twilioTTSFallbackService = twilioTTSFallbackService;
        this.callRepository = callRepository;
        this.sessionRepository = sessionRepository;
        this.properties = properties;
        this.callEscalationService = callEscalationService;
        this.mediaStreamService = mediaStreamService;
    }

    /**
     * Sends the initial greeting to the caller.
     * <p>
     * This method is called after pipeline initialization to greet the caller.
     * It can use either AI-generated contextual greetings or a default message.
     *
     * @param streamSid      Twilio stream SID
     * @param tenantId       Tenant ID
     * @param conversationId Conversation ID
     * @return Result indicating success or failure
     */
    @Transactional
    public Result<Void> sendInitialGreeting(String streamSid, UUID tenantId, UUID conversationId) {
        MDC.put("streamSid", streamSid);
        MDC.put("conversationId", conversationId.toString());

        try {
            logger.info("Sending initial greeting for stream {}, conversation {}", streamSid, conversationId);

            String greetingMessage;

            // Use AI-generated greeting if enabled
            if (properties.isUseAIGeneratedGreeting()) {
                // Try to generate contextual greeting using conversation service
                Result<ConversationResponse> greetingResult = conversationService.processUtteranceWithOrchestration(
                        tenantId,
                        conversationId,
                        "[SYSTEM: Generate initial greeting for caller]"
                );

                if (greetingResult.isSuccess()) {
                    ConversationResponse response = greetingResult.getValue().orElseThrow();
                    greetingMessage = response.responseText();
                    logger.debug("Using AI-generated greeting");
                } else {
                    // Fallback to default greeting
                    logger.warn("Failed to generate AI greeting, using default: {}",
                            greetingResult.getError().orElse("Unknown error"));
                    greetingMessage = properties.getDefaultGreetingMessage();
                }
            } else {
                // Use default greeting
                greetingMessage = properties.getDefaultGreetingMessage();
                logger.debug("Using default greeting message");
            }

            // Send greeting through TTS
            Result<Void> ttsResult = speechSynthesisService.speak(streamSid, greetingMessage);

            if (ttsResult.isFailure()) {
                logger.error("Failed to send greeting via TTS: {}",
                        ttsResult.getError().orElse("Unknown error"));

                // Track TTS error
                ErrorTracker tracker = errorTrackers.computeIfAbsent(streamSid, _ -> new ErrorTracker());
                tracker.recordTTSError();

                return Result.failure("Failed to send greeting: " + ttsResult.getError().orElse("Unknown error"));
            }

            logger.info("Initial greeting sent successfully for stream {}", streamSid);
            return Result.success(null);

        } catch (Exception e) {
            logger.error("Failed to send initial greeting for stream {}", streamSid, e);
            return Result.failure("Failed to send greeting: " + e.getMessage());
        } finally {
            MDC.clear();
        }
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

            // Update last user utterance time (Stage 10.1 - Phase 5)
            lastUserUtteranceTime.put(streamSid, Instant.now());
            silencePromptSent.put(streamSid, false); // Reset silence prompt flag on new utterance

            // Check for conversation timeout (Stage 10.1 - Phase 5)
            VoiceProcessingMetrics metrics = metricsMap.get(streamSid);
            if (metrics != null) {
                Duration conversationDuration = Duration.between(metrics.getCreatedAt(), Instant.now());
                long maxDurationSeconds = properties.getConversationTimeoutSeconds();

                if (conversationDuration.getSeconds() >= maxDurationSeconds) {
                    logger.warn("Conversation timeout reached for stream {} ({}s >= {}s)",
                            streamSid, conversationDuration.getSeconds(), maxDurationSeconds);
                    return handleConversationTimeout(streamSid, tenantId, conversationId, call, session);
                }
            }

            // Get or create error tracker
            ErrorTracker errorTracker = errorTrackers.computeIfAbsent(streamSid, _ -> new ErrorTracker());

            // Check if already escalated - skip further processing
            // Note: We check degradation levels AFTER errors are recorded, not at the start
            // This allows errors to accumulate properly before triggering escalation
            if (errorTracker.hasEscalated) {
                logger.debug("Skipping legacy auto-escalation check - already escalated");
                // Continue processing despite escalation
            } else if (properties.isEnableAutoEscalationOnCriticalErrors() &&
                    errorTracker.shouldEscalate(properties.getMaxConsecutiveErrors())) {
                logger.warn("Auto-escalating stream {} due to {} consecutive errors",
                        streamSid, errorTracker.getMaxConsecutiveErrors());
                return handleAutoEscalation(streamSid, session, call, tenantId, conversationId, errorTracker);
            }

            // Check STT confidence threshold
            if (confidence < properties.getMinConfidenceThreshold()) {
                logger.warn("Low STT confidence ({}) for stream {}, requesting clarification",
                        confidence, streamSid);
                errorTracker.recordSTTError();

                // Check if we've reached critical degradation after STT error (only if not already escalated)
                if (errorTracker.getDegradationLevel() == DegradationLevel.CRITICAL &&
                        properties.isEnableAutoEscalationOnCriticalErrors() &&
                        !errorTracker.hasEscalated) {
                    logger.error("Critical degradation after STT error for stream {}", streamSid);
                    return handleCriticalDegradation(streamSid, session, call, tenantId, conversationId, errorTracker);
                }

                return handleLowConfidence(streamSid, tenantId, conversationId, transcript);
            }

            // Track metrics (reuse metrics variable declared above)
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
                errorTracker.recordLLMError();

                // Check if we've reached critical degradation after this error (only if not already escalated)
                if (errorTracker.getDegradationLevel() == DegradationLevel.CRITICAL &&
                        properties.isEnableAutoEscalationOnCriticalErrors() &&
                        !errorTracker.hasEscalated) {
                    logger.error("Critical degradation after LLM error for stream {}", streamSid);
                    return handleCriticalDegradation(streamSid, session, call, tenantId, conversationId, errorTracker);
                }

                return handleProcessingError(streamSid, tenantId, conversationId, errorTracker);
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

            // Handle goodbye state (Stage 10.1 - Phase 2)
            if (response.currentState() == com.worksphere.secretary.conversation.domain.model.ConversationState.GOODBYE) {
                logger.info("Conversation ending for stream {}", streamSid);
                return handleGoodbye(streamSid, response);
            }

            // Send response to TTS
            Instant ttsStart = Instant.now();
            Result<Void> ttsResult = speechSynthesisService.speak(streamSid, response.responseText());

            if (ttsResult.isFailure()) {
                logger.error("TTS failed for stream {}: {}",
                        streamSid, ttsResult.getError().orElse("Unknown error"));
                errorTracker.recordTTSError();

                // Try fallback to Twilio TTS if enabled (Stage 10.1 - Phase 4)
                if (properties.isEnableFallbackToTwilioTTS() && twilioTTSFallbackService.isAvailable(streamSid)) {
                    logger.info("Attempting fallback to Twilio TTS for stream {}", streamSid);
                    Result<Void> fallbackResult = twilioTTSFallbackService.speak(streamSid, response.responseText());

                    if (fallbackResult.isSuccess()) {
                        logger.info("Twilio TTS fallback succeeded for stream {}", streamSid);
                        errorTracker.recordTTSFallback();
                        // Don't reset errors - we're in degraded mode
                    } else {
                        logger.error("Twilio TTS fallback also failed: {}",
                                fallbackResult.getError().orElse("Unknown error"));
                    }
                }

                // Check degradation level after TTS error (Stage 10.1 - Phase 4)
                DegradationLevel currentLevel = errorTracker.getDegradationLevel();

                if (currentLevel == DegradationLevel.CRITICAL &&
                        properties.isEnableAutoEscalationOnCriticalErrors() &&
                        !errorTracker.hasEscalated) {
                    logger.error("Critical degradation after TTS errors for stream {}", streamSid);
                    return handleCriticalDegradation(streamSid, session, call, tenantId, conversationId, errorTracker);
                } else if (currentLevel == DegradationLevel.MODERATE &&
                        properties.isEnableProactiveEscalationOffer() &&
                        !errorTracker.hasOfferedEscalation &&
                        !errorTracker.hasEscalated) {
                    logger.warn("Moderate degradation after TTS errors for stream {}, offering escalation", streamSid);
                    return handleModerateDegradation(streamSid, tenantId, conversationId, errorTracker);
                }

                // Don't fail the entire pipeline due to TTS failure
                // The conversation state was still updated successfully
                logger.warn("Continuing without TTS for stream {}", streamSid);
            } else {
                // Reset consecutive errors only when BOTH LLM and TTS succeed
                // This allows TTS errors to accumulate and trigger auto-escalation
                errorTracker.resetConsecutiveErrors();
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
     * Sends a mark message to Twilio and waits for it to be played back.
     * This replaces Thread.sleep() for reliable TTS completion detection.
     * Falls back to Thread.sleep() if mark is not received within timeout.
     *
     * @param streamSid Stream SID
     * @param timeoutMs Maximum time to wait for the mark event
     */
    private void awaitTTSCompletion(String streamSid, long timeoutMs) {
        String markName = streamSid + "-tts-" + markCounter.getAndIncrement();
        mediaStreamService.sendMarkAndRegister(streamSid, markName);
        boolean received = mediaStreamService.awaitMark(markName, timeoutMs);

        if (received) {
            logger.debug("TTS completion confirmed via mark for stream {}", streamSid);
        } else {
            logger.debug("Mark timeout for stream {}, TTS may still be playing", streamSid);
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
     * @param errorTracker   Error tracker for this stream
     * @return Result with error recovery response
     */
    private Result<ConversationResponse> handleProcessingError(
            String streamSid,
            UUID tenantId,
            UUID conversationId,
            ErrorTracker errorTracker
    ) {
        logger.debug("Handling processing error for stream {}", streamSid);

        String errorMessage = properties.getProcessingErrorMessage();

        // Attempt to send error message to TTS
        Result<Void> ttsResult = speechSynthesisService.speak(streamSid, errorMessage);

        if (ttsResult.isFailure()) {
            logger.error("Failed to send error message via TTS: {}",
                    ttsResult.getError().orElse("Unknown error"));
            errorTracker.recordTTSError();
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
     * Handles auto-escalation when error threshold is exceeded.
     * <p>
     * Stage 10.1 - Phase 3: Error Recovery
     *
     * @param streamSid      Stream SID
     * @param session        Media stream session
     * @param call           Current call
     * @param tenantId       Tenant ID
     * @param conversationId Conversation ID
     * @param errorTracker   Error tracker for this stream
     * @return Result with escalation response
     */
    private Result<ConversationResponse> handleAutoEscalation(
            String streamSid,
            MediaStreamSession session,
            Call call,
            UUID tenantId,
            UUID conversationId,
            ErrorTracker errorTracker
    ) {
        logger.warn("Auto-escalating stream {} due to repeated errors", streamSid);

        // Mark that escalation has been initiated
        errorTracker.hasEscalated = true;

        String escalationMessage = "Przepraszam, mam problemy techniczne. Łączę Cię z naszym konsultantem.";

        // Speak escalation message
        Result<Void> ttsResult = speechSynthesisService.speak(streamSid, escalationMessage);

        if (ttsResult.isFailure()) {
            logger.error("Failed to speak auto-escalation message: {}",
                    ttsResult.getError().orElse("Unknown error"));
        }

        // Wait for TTS completion via mark event (fallback timeout: 5s)
        awaitTTSCompletion(streamSid, 5000);

        // Execute escalation
        Map<String, Object> context = new HashMap<>();
        context.put("reason", "auto_escalation");
        context.put("error_count", errorTrackers.get(streamSid).totalErrors);

        Result<Void> escalationResult = callEscalationService.executeEscalation(
                call.getId(),
                tenantId,
                context
        );

        if (escalationResult.isFailure()) {
            logger.error("Auto-escalation failed for call {}: {}",
                    call.getId(), escalationResult.getError().orElse("Unknown error"));
            return Result.failure("Auto-escalation failed: " + escalationResult.getError().orElse("Unknown error"));
        }

        // Create escalation response
        ConversationResponse response = ConversationResponse.of(
                conversationId,
                escalationMessage,
                com.worksphere.secretary.conversation.domain.model.ConversationAction.ESCALATE,
                com.worksphere.secretary.conversation.domain.model.ConversationState.ESCALATION,
                false,
                java.util.Collections.emptyMap(),
                0.0
        );

        // Signal call termination after escalation
        mediaStreamService.markPendingTermination(streamSid);

        logger.info("Auto-escalation executed successfully for call {}", call.getId());
        return Result.success(response);
    }

    /**
     * Handles moderate degradation by offering escalation to the user.
     * <p>
     * Stage 10.1 - Phase 4: Graceful Degradation
     *
     * @param streamSid      Stream SID
     * @param tenantId       Tenant ID
     * @param conversationId Conversation ID
     * @param errorTracker   Error tracker for this stream
     * @return Result with escalation offer response
     */
    private Result<ConversationResponse> handleModerateDegradation(
            String streamSid,
            UUID tenantId,
            UUID conversationId,
            ErrorTracker errorTracker
    ) {
        logger.info("Offering escalation due to moderate degradation for stream {}", streamSid);

        String offerMessage = properties.getDegradationEscalationOfferMessage();

        // Mark that we've offered escalation to avoid repeated offers
        errorTracker.hasOfferedEscalation = true;

        // Send offer via TTS (try fallback if primary fails)
        Result<Void> ttsResult = speechSynthesisService.speak(streamSid, offerMessage);

        if (ttsResult.isFailure() && properties.isEnableFallbackToTwilioTTS()) {
            logger.warn("Primary TTS failed for escalation offer, trying fallback");
            twilioTTSFallbackService.speak(streamSid, offerMessage);
        }

        // Create response indicating we're offering escalation
        ConversationResponse response = ConversationResponse.of(
                conversationId,
                offerMessage,
                com.worksphere.secretary.conversation.domain.model.ConversationAction.REQUEST_CLARIFICATION,
                com.worksphere.secretary.conversation.domain.model.ConversationState.INFO_QUERY,
                true, // requires clarification
                java.util.Collections.emptyMap(),
                0.0
        );

        return Result.success(response);
    }

    /**
     * Handles critical degradation by forcing escalation.
     * <p>
     * Stage 10.1 - Phase 4: Graceful Degradation
     *
     * @param streamSid      Stream SID
     * @param session        Media stream session
     * @param call           Current call
     * @param tenantId       Tenant ID
     * @param conversationId Conversation ID
     * @param errorTracker   Error tracker for this stream
     * @return Result with forced escalation response
     */
    private Result<ConversationResponse> handleCriticalDegradation(
            String streamSid,
            MediaStreamSession session,
            Call call,
            UUID tenantId,
            UUID conversationId,
            ErrorTracker errorTracker
    ) {
        logger.error("Forcing escalation due to critical degradation for stream {}", streamSid);

        // Mark that escalation has been initiated
        errorTracker.hasEscalated = true;

        String criticalMessage = properties.getCriticalDegradationMessage();

        // Try to speak message via any available TTS
        Result<Void> ttsResult = speechSynthesisService.speak(streamSid, criticalMessage);

        if (ttsResult.isFailure()) {
            logger.error("Primary TTS failed for critical message, trying fallback");

            if (properties.isEnableFallbackToTwilioTTS()) {
                Result<Void> fallbackResult = twilioTTSFallbackService.speak(streamSid, criticalMessage);

                if (fallbackResult.isFailure()) {
                    logger.error("All TTS methods failed - proceeding with silent escalation");
                }
            }
        }

        // Wait for TTS completion via mark event (fallback timeout: 5s)
        awaitTTSCompletion(streamSid, 5000);

        // Execute forced escalation
        Map<String, Object> context = new HashMap<>();
        context.put("reason", "critical_degradation");
        context.put("degradation_level", errorTracker.getDegradationLevel().name());
        context.put("error_count", errorTracker.totalErrors);
        context.put("tts_fallback_count", errorTracker.ttsFallbackCount);

        Result<Void> escalationResult = callEscalationService.executeEscalation(
                call.getId(),
                tenantId,
                context
        );

        if (escalationResult.isFailure()) {
            logger.error("Critical escalation failed for call {}: {}",
                    call.getId(), escalationResult.getError().orElse("Unknown error"));
            return Result.failure("Critical escalation failed: " + escalationResult.getError().orElse("Unknown error"));
        }

        // Create escalation response
        ConversationResponse response = ConversationResponse.of(
                conversationId,
                criticalMessage,
                com.worksphere.secretary.conversation.domain.model.ConversationAction.ESCALATE,
                com.worksphere.secretary.conversation.domain.model.ConversationState.ESCALATION,
                false,
                java.util.Collections.emptyMap(),
                0.0
        );

        // Signal call termination after critical escalation
        mediaStreamService.markPendingTermination(streamSid);

        logger.info("Critical degradation escalation executed successfully for call {}", call.getId());
        return Result.success(response);
    }

    /**
     * Handles conversation timeout when maximum duration is reached.
     * <p>
     * Stage 10.1 - Phase 5: Timeout Handling
     *
     * @param streamSid      Stream SID
     * @param tenantId       Tenant ID
     * @param conversationId Conversation ID
     * @param call           Current call
     * @param session        Media stream session
     * @return Result with timeout response
     */
    private Result<ConversationResponse> handleConversationTimeout(
            String streamSid,
            UUID tenantId,
            UUID conversationId,
            Call call,
            MediaStreamSession session
    ) {
        logger.warn("Handling conversation timeout for stream {}", streamSid);

        String timeoutMessage = properties.getConversationTimeoutMessage();

        // Speak timeout message
        Result<Void> ttsResult = speechSynthesisService.speak(streamSid, timeoutMessage);

        if (ttsResult.isFailure() && properties.isEnableFallbackToTwilioTTS()) {
            logger.warn("Primary TTS failed for timeout message, trying fallback");
            twilioTTSFallbackService.speak(streamSid, timeoutMessage);
        }

        // Wait for TTS completion via mark event (fallback timeout: 5s)
        awaitTTSCompletion(streamSid, 5000);

        // Execute escalation (offer to connect with consultant)
        Map<String, Object> context = new HashMap<>();
        context.put("reason", "conversation_timeout");

        Result<Void> escalationResult = callEscalationService.executeEscalation(
                call.getId(),
                tenantId,
                context
        );

        if (escalationResult.isFailure()) {
            logger.error("Escalation failed for timeout on call {}: {}",
                    call.getId(), escalationResult.getError().orElse("Unknown error"));
        }

        // Create timeout response
        ConversationResponse response = ConversationResponse.of(
                conversationId,
                timeoutMessage,
                com.worksphere.secretary.conversation.domain.model.ConversationAction.ESCALATE,
                com.worksphere.secretary.conversation.domain.model.ConversationState.ESCALATION,
                false,
                java.util.Collections.emptyMap(),
                0.0
        );

        // Signal call termination after timeout escalation
        mediaStreamService.markPendingTermination(streamSid);

        logger.info("Conversation timeout handled for call {}", call.getId());
        return Result.success(response);
    }

    /**
     * Handles silence timeout by sending "Are you still there?" prompt.
     * <p>
     * Stage 10.1 - Phase 5: Timeout Handling
     *
     * @param streamSid      Stream SID
     * @param tenantId       Tenant ID
     * @param conversationId Conversation ID
     * @return Result with silence prompt response
     */
    private Result<ConversationResponse> handleSilenceTimeout(
            String streamSid,
            UUID tenantId,
            UUID conversationId
    ) {
        logger.info("Handling silence timeout for stream {}", streamSid);

        String silenceMessage = properties.getSilencePromptMessage();

        // Mark that we've sent the silence prompt
        silencePromptSent.put(streamSid, true);

        // Speak silence prompt
        Result<Void> ttsResult = speechSynthesisService.speak(streamSid, silenceMessage);

        if (ttsResult.isFailure()) {
            logger.error("Failed to speak silence prompt: {}",
                    ttsResult.getError().orElse("Unknown error"));

            if (properties.isEnableFallbackToTwilioTTS()) {
                twilioTTSFallbackService.speak(streamSid, silenceMessage);
            }
        }

        // Create silence prompt response
        ConversationResponse response = ConversationResponse.of(
                conversationId,
                silenceMessage,
                com.worksphere.secretary.conversation.domain.model.ConversationAction.REQUEST_CLARIFICATION,
                com.worksphere.secretary.conversation.domain.model.ConversationState.INFO_QUERY,
                true, // requires clarification
                java.util.Collections.emptyMap(),
                0.0
        );

        return Result.success(response);
    }

    /**
     * Handles extended silence by ending the call gracefully.
     * <p>
     * Stage 10.1 - Phase 5: Timeout Handling
     *
     * @param streamSid      Stream SID
     * @param conversationId Conversation ID
     * @return Result with goodbye response
     */
    private Result<ConversationResponse> handleExtendedSilence(
            String streamSid,
            UUID conversationId
    ) {
        logger.warn("Handling extended silence for stream {} - ending call", streamSid);

        String goodbyeMessage = properties.getExtendedSilenceGoodbyeMessage();

        // Speak goodbye message
        Result<Void> ttsResult = speechSynthesisService.speak(streamSid, goodbyeMessage);

        if (ttsResult.isFailure() && properties.isEnableFallbackToTwilioTTS()) {
            logger.warn("Primary TTS failed for extended silence goodbye, trying fallback");
            twilioTTSFallbackService.speak(streamSid, goodbyeMessage);
        }

        // Wait for TTS completion via mark event (fallback timeout matches configured wait time)
        awaitTTSCompletion(streamSid, properties.getGoodbyeTTSCompletionWaitMs());

        // Signal call termination
        mediaStreamService.markPendingTermination(streamSid);

        // Create goodbye response
        ConversationResponse response = ConversationResponse.of(
                conversationId,
                goodbyeMessage,
                com.worksphere.secretary.conversation.domain.model.ConversationAction.END_CONVERSATION,
                com.worksphere.secretary.conversation.domain.model.ConversationState.GOODBYE,
                false,
                java.util.Collections.emptyMap(),
                0.0
        );

        logger.info("Extended silence handled for stream {} - call ending", streamSid);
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

            ErrorTracker errorTracker = errorTrackers.remove(streamSid);
            if (errorTracker != null && errorTracker.totalErrors > 0) {
                logger.info("Error summary for stream {}: totalErrors={}, degradationLevel={}, ttsFallbacks={}",
                        streamSid, errorTracker.totalErrors, errorTracker.getDegradationLevel(),
                        errorTracker.ttsFallbackCount);
            }

            // Clean up timeout tracking (Stage 10.1 - Phase 5)
            lastUserUtteranceTime.remove(streamSid);
            silencePromptSent.remove(streamSid);

        } finally {
            MDC.clear();
        }
    }

    /**
     * Scheduled task that checks all active streams for silence timeouts.
     * Runs every 10 seconds.
     * <p>
     * Stage 10.1 - Phase 5: Timeout Handling
     */
    @Scheduled(fixedDelay = 10000) // Check every 10 seconds
    public void checkSilenceTimeouts() {
        Instant now = Instant.now();

        for (Map.Entry<String, Instant> entry : lastUserUtteranceTime.entrySet()) {
            String streamSid = entry.getKey();
            Instant lastUtterance = entry.getValue();

            try {
                Duration silenceDuration = Duration.between(lastUtterance, now);
                long silenceSeconds = silenceDuration.getSeconds();

                Boolean promptSent = silencePromptSent.getOrDefault(streamSid, false);

                // Check for extended silence (after prompt was sent)
                if (promptSent && silenceSeconds >= properties.getSilencePromptTimeoutSeconds()) {
                    logger.warn("Extended silence detected for stream {} ({}s), ending call",
                            streamSid, silenceSeconds);

                    UUID conversationId = streamToConversationMap.get(streamSid);
                    if (conversationId != null) {
                        handleExtendedSilence(streamSid, conversationId);
                    }

                    // Clean up this stream
                    lastUserUtteranceTime.remove(streamSid);
                    silencePromptSent.remove(streamSid);
                }
                // Check for initial silence (before prompt sent)
                else if (!promptSent && silenceSeconds >= properties.getUserSilenceTimeoutSeconds()) {
                    logger.info("Silence timeout detected for stream {} ({}s), sending prompt",
                            streamSid, silenceSeconds);

                    UUID conversationId = streamToConversationMap.get(streamSid);
                    UUID tenantId = getTenantIdForStream(streamSid);

                    if (conversationId != null && tenantId != null) {
                        handleSilenceTimeout(streamSid, tenantId, conversationId);
                    }
                }

            } catch (Exception e) {
                logger.error("Error checking silence timeout for stream {}", streamSid, e);
            }
        }
    }

    /**
     * Helper method to get tenant ID for a stream.
     *
     * @param streamSid Stream SID
     * @return Tenant ID or null if not found
     */
    private UUID getTenantIdForStream(String streamSid) {
        try {
            Optional<MediaStreamSession> sessionOpt = sessionRepository.findByStreamSid(streamSid);
            if (sessionOpt.isEmpty()) {
                return null;
            }

            Optional<Call> callOpt = callRepository.findById(sessionOpt.get().getCallId());
            return callOpt.map(Call::getTenantId).orElse(null);

        } catch (Exception e) {
            logger.error("Error getting tenant ID for stream {}", streamSid, e);
            return null;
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

            // 2. Wait for TTS completion via mark event (fallback timeout: 5s)
            awaitTTSCompletion(streamSid, 5000);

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

            // Signal call termination after escalation
            mediaStreamService.markPendingTermination(streamSid);

            logger.info("Escalation executed successfully for call {}", call.getId());
            return Result.success(response);

        } catch (Exception e) {
            logger.error("Failed to handle escalation for stream {}", streamSid, e);
            return Result.failure("Escalation handling failed: " + e.getMessage());
        }
    }

    /**
     * Handles conversation ending with goodbye message.
     * <p>
     * Flow (Stage 10.1 - Phase 2):
     * 1. Speak goodbye message to caller
     * 2. Wait for TTS to complete
     * 3. Mark conversation as ready for termination
     *
     * @param streamSid Stream SID
     * @param response  Conversation response with goodbye message
     * @return Result with conversation response
     */
    private Result<ConversationResponse> handleGoodbye(
            String streamSid,
            ConversationResponse response
    ) {
        logger.info("Handling goodbye for stream {}", streamSid);

        try {
            // 1. Speak goodbye message (from LLM response or default)
            String goodbyeMessage = response.responseText();
            if (goodbyeMessage == null || goodbyeMessage.isBlank()) {
                goodbyeMessage = properties.getDefaultGoodbyeMessage();
            }

            Result<Void> ttsResult = speechSynthesisService.speak(streamSid, goodbyeMessage);

            if (ttsResult.isFailure()) {
                logger.error("Failed to speak goodbye message: {}",
                        ttsResult.getError().orElse("Unknown error"));
                // Continue with termination anyway
            }

            // 2. Wait for TTS completion via mark event (fallback timeout matches configured wait time)
            awaitTTSCompletion(streamSid, properties.getGoodbyeTTSCompletionWaitMs());

            // 3. Signal call termination - handler will close WebSocket after buffer drains
            mediaStreamService.markPendingTermination(streamSid);
            logger.info("Goodbye message completed for stream {}, call marked for termination", streamSid);
            return Result.success(response);

        } catch (Exception e) {
            logger.error("Failed to handle goodbye for stream {}", streamSid, e);
            return Result.failure("Goodbye handling failed: " + e.getMessage());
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

    /**
     * Gets the number of active calls with metrics.
     * Used for Prometheus metrics export (Etap 10.3).
     *
     * @return Count of active calls
     */
    public int getActiveMetricsCount() {
        return metricsMap.size();
    }

    /**
     * Gets aggregated metrics summary across all active calls.
     * Used for Prometheus metrics export (Etap 10.3).
     *
     * @return Summary of metrics
     */
    public VoiceProcessingMetrics.Summary getMetricsSummary() {
        List<VoiceProcessingMetrics> allMetrics = new ArrayList<>(metricsMap.values());
        return VoiceProcessingMetrics.Summary.from(allMetrics);
    }
}
