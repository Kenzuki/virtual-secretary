package com.worksphere.secretary.telephony.application;

import com.worksphere.secretary.booking.infrastructure.eventstore.DomainEventStore;
import com.worksphere.secretary.booking.infrastructure.outbox.OutboxPublisher;
import com.worksphere.secretary.conversation.domain.model.CallerId;
import com.worksphere.secretary.conversation.domain.model.Conversation;
import com.worksphere.secretary.conversation.repository.ConversationRepository;
import com.worksphere.secretary.domain.core.DomainEvent;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.config.TwilioProperties;
import com.worksphere.secretary.telephony.domain.model.*;
import com.worksphere.secretary.telephony.infrastructure.logging.LogMasker;
import com.worksphere.secretary.telephony.infrastructure.security.RecordingTokenException;
import com.worksphere.secretary.telephony.infrastructure.security.RecordingTokenService;
import com.worksphere.secretary.telephony.infrastructure.twilio.TwilioCallManager;
import com.worksphere.secretary.telephony.repository.CallRepository;
import com.worksphere.secretary.telephony.repository.MediaStreamSessionRepository;
import io.jsonwebtoken.Claims;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Application service for managing calls.
 * <p>
 * Coordinates between domain model and repository.
 */
@Service
public class CallService {

    private static final Logger logger = LoggerFactory.getLogger(CallService.class);

    private final CallRepository callRepository;
    private final ConversationRepository conversationRepository;
    private final MediaStreamSessionRepository sessionRepository;
    private final DomainEventStore eventStore;
    private final OutboxPublisher outboxPublisher;
    private final TwilioCallManager twilioCallManager;
    private final CacheManager cacheManager;
    private final RecordingTokenService recordingTokenService;
    private final TwilioProperties twilioProperties;

    public CallService(
            CallRepository callRepository,
            ConversationRepository conversationRepository,
            MediaStreamSessionRepository sessionRepository,
            DomainEventStore eventStore,
            OutboxPublisher outboxPublisher,
            TwilioCallManager twilioCallManager,
            CacheManager cacheManager,
            RecordingTokenService recordingTokenService,
            TwilioProperties twilioProperties
    ) {
        this.callRepository = callRepository;
        this.conversationRepository = conversationRepository;
        this.sessionRepository = sessionRepository;
        this.eventStore = eventStore;
        this.outboxPublisher = outboxPublisher;
        this.twilioCallManager = twilioCallManager;
        this.cacheManager = cacheManager;
        this.recordingTokenService = recordingTokenService;
        this.twilioProperties = twilioProperties;
    }

    /**
     * Creates a new incoming call.
     *
     * @param tenantId the tenant identifier
     * @param twilioCallSid the Twilio Call SID
     * @param callerId the caller's phone number
     * @return the created Call
     */
    @Transactional
    @CacheEvict(
            value = "calls",
            key = "#twilioCallSid.value()",
            condition = "#result != null"
    )
    public Call createIncomingCall(
            UUID tenantId,
            TwilioCallSid twilioCallSid,
            CallerId callerId
    ) {
        logger.info("Creating incoming call for tenant {} from caller {}", tenantId, callerId.masked());

        // Check if call already exists (idempotency)
        Optional<Call> existing = callRepository.findByTwilioCallSid(twilioCallSid.value());
        if (existing.isPresent()) {
            logger.debug("Call {} already exists, returning existing call", twilioCallSid);
            return existing.get();
        }

        Call call = Call.initiate(
                tenantId,
                twilioCallSid,
                callerId,
                null, // recipient not applicable for inbound
                CallDirection.INBOUND
        );

        call = callRepository.save(call);

        // Store and publish domain events
        List<DomainEvent> events = call.getDomainEvents();
        if (!events.isEmpty()) {
            eventStore.storeAll(events, "Call", call.getId().toString(), tenantId.toString());
            outboxPublisher.publishAll(events, "Call", call.getId().toString(), tenantId.toString());
            logger.debug("Stored and published {} domain events for call {}", events.size(), call.getId());
        }
        call.clearDomainEvents();

        logger.info("Created incoming call {} with ID {}", twilioCallSid, call.getId());
        return call;
    }

    /**
     * Updates the status of a call based on Twilio callbacks.
     *
     * @param twilioCallSid the Twilio Call SID
     * @param status the new call status
     * @param duration the call duration (null if not applicable)
     */
    @Transactional
    @CacheEvict(
            value = "calls",
            key = "#twilioCallSid.value()"
    )
    public Result<Void> updateCallStatus(
            TwilioCallSid twilioCallSid,
            CallStatus status,
            Integer duration
    ) {
        logger.info("Updating call {} to status {} with duration {}", twilioCallSid, status, duration);

        Optional<Call> callOpt = callRepository.findByTwilioCallSid(twilioCallSid.value());
        if (callOpt.isEmpty()) {
            logger.warn("Ignoring status callback for untracked call SID: {}", twilioCallSid);
            return Result.failure("Untracked call SID: " + twilioCallSid);
        }
        Call call = callOpt.get();

        Result<Call> result;
        switch (status) {
            case IN_PROGRESS -> result = call.answer();
            case COMPLETED -> result = call.end(CallDuration.ofSeconds(duration != null ? duration : 0));
            case FAILED, NO_ANSWER -> result = call.fail("Call " + status.name().toLowerCase().replace('_', ' '));
            default -> {
                logger.warn("Unexpected status update: {} for call {}", status, twilioCallSid);
                return Result.failure("Unexpected status: " + status);
            }
        }

        if (result.isFailure()) {
            logger.error("Failed to update call {} status: {}", twilioCallSid, result.getError().orElse("Unknown"));
            return Result.failure("Failed to update call status: " + result.getError().orElse("Unknown"));
        }

        callRepository.save(call);
        evictCallByIdKey(call.getId(), call.getTenantId());

        // Store and publish domain events
        List<DomainEvent> events = call.getDomainEvents();
        if (!events.isEmpty()) {
            eventStore.storeAll(events, "Call", call.getId().toString(), call.getTenantId().toString());
            outboxPublisher.publishAll(events, "Call", call.getId().toString(), call.getTenantId().toString());
            logger.debug("Stored and published {} domain events for call {}", events.size(), call.getId());
        }
        call.clearDomainEvents();

        logger.info("Updated call {} to status {}", twilioCallSid, status);
        return Result.success(null);
    }

    /**
     * Attaches recording information to a call.
     *
     * @param twilioCallSid the Twilio Call SID
     * @param recordingUrl the URL of the recording
     * @param durationSeconds the duration in seconds
     * @param recordingSid the Twilio Recording SID (nullable)
     */
    @Transactional
    @CacheEvict(
            value = "calls",
            key = "#twilioCallSid.value()"
    )
    public Result<Void> attachRecording(
            TwilioCallSid twilioCallSid,
            String recordingUrl,
            int durationSeconds,
            String recordingSid
    ) {
        logger.info("Attaching recording to call {}: {} ({}s)", twilioCallSid, recordingUrl, durationSeconds);

        Optional<Call> callOpt = callRepository.findByTwilioCallSid(twilioCallSid.value());
        if (callOpt.isEmpty()) {
            logger.warn("Ignoring recording callback for untracked call SID: {}", twilioCallSid);
            return Result.failure("Untracked call SID: " + twilioCallSid);
        }
        Call call = callOpt.get();

        call.attachRecording(recordingUrl, durationSeconds, recordingSid);
        callRepository.save(call);
        evictCallByIdKey(call.getId(), call.getTenantId());

        logger.info("Attached recording to call {}", twilioCallSid);
        return Result.success(null);
    }

    /**
     * Links a call to a conversation.
     *
     * @param twilioCallSid the Twilio Call SID
     * @param conversationId the conversation ID
     */
    @Transactional
    @CacheEvict(
            value = "calls",
            key = "#twilioCallSid.value()"
    )
    public Result<Void> linkConversation(TwilioCallSid twilioCallSid, UUID conversationId) {
        logger.info("Linking call {} to conversation {}", twilioCallSid, conversationId);

        Optional<Call> callOpt = callRepository.findByTwilioCallSid(twilioCallSid.value());
        if (callOpt.isEmpty()) {
            logger.error("Call not found for Twilio SID: {}", twilioCallSid);
            return Result.failure("Call not found: " + twilioCallSid);
        }
        Call call = callOpt.get();

        call.linkConversation(conversationId);
        callRepository.save(call);
        evictCallByIdKey(call.getId(), call.getTenantId());

        logger.info("Linked call {} to conversation {}", twilioCallSid, conversationId);
        return Result.success(null);
    }

    /**
     * Retrieves a call by Twilio Call SID.
     *
     * @param twilioCallSid the Twilio Call SID
     * @return Optional containing the call if found
     */
    @Transactional(readOnly = true)
    public Optional<Call> getCallByTwilioSid(TwilioCallSid twilioCallSid) {
        return callRepository.findByTwilioCallSid(twilioCallSid.value());
    }

    /**
     * Retrieves a call by ID and tenant ID.
     *
     * @param callId the call ID
     * @param tenantId the tenant ID
     * @return Optional containing the call if found
     */
    @Transactional(readOnly = true)
    public Optional<Call> getCall(UUID callId, UUID tenantId) {
        return callRepository.findByIdAndTenantId(callId, tenantId);
    }

    /**
     * Retrieves a call with transcript by ID and tenant ID.
     * This method eagerly loads the conversation and media stream session
     * to include transcript data in the response.
     *
     * @param callId the call ID
     * @param tenantId the tenant ID
     * @return Optional containing CallWithTranscript if found
     */
    @Transactional(readOnly = true)
    public Optional<CallWithTranscript> getCallWithTranscript(UUID callId, UUID tenantId) {
        Optional<Call> callOpt = callRepository.findByIdAndTenantId(callId, tenantId);
        if (callOpt.isEmpty()) {
            return Optional.empty();
        }

        Call call = callOpt.get();
        Conversation conversation = null;
        MediaStreamSession session;

        // Fetch conversation if linked
        if (call.getConversationId() != null) {
            conversation = conversationRepository
                .findByIdAndTenantId(call.getConversationId(), tenantId)
                .orElse(null);
        }

        // Fetch media stream session for raw transcript
        session = sessionRepository
            .findByCallId(callId)
            .orElse(null);

        return Optional.of(new CallWithTranscript(call, conversation, session));
    }

    /**
     * Value object containing Call with its associated Conversation and MediaStreamSession.
     * Used to pass transcript data from service to controller.
     */
    public record CallWithTranscript(
        Call call,
        Conversation conversation,
        MediaStreamSession session
    ) {}

    /**
     * Retrieves all active calls for a tenant.
     *
     * @param tenantId the tenant ID
     * @return list of active calls
     */
    @Transactional(readOnly = true)
    public List<Call> getActiveCalls(UUID tenantId) {
        return callRepository.findByTenantIdAndStatusInOrderByCreatedAtDesc(
                tenantId,
                List.of(CallStatus.INITIATED, CallStatus.IN_PROGRESS)
        );
    }

    /**
     * Retrieves all calls for a tenant.
     *
     * @param tenantId the tenant ID
     * @return list of calls
     */
    @Transactional(readOnly = true)
    public List<Call> getAllCalls(UUID tenantId) {
        return callRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
    }

    /**
     * Counts active calls for a tenant.
     *
     * @param tenantId the tenant ID
     * @return count of active calls
     */
    @Transactional(readOnly = true)
    public long countActiveCalls(UUID tenantId) {
        return callRepository.countByTenantIdAndStatusIn(
                tenantId,
                List.of(CallStatus.INITIATED, CallStatus.IN_PROGRESS)
        );
    }

    /**
     * Retrieves calls with pagination and filtering.
     *
     * @param tenantId the tenant ID
     * @param status optional status filter
     * @param callerId optional caller ID filter
     * @param startDate optional start date filter
     * @param endDate optional end date filter
     * @param hasRecording optional recording filter
     * @param pageable pagination parameters
     * @return page of calls matching the filters
     */
    @Transactional(readOnly = true)
    public Page<Call> getCallsPaginated(
            UUID tenantId,
            Optional<CallStatus> status,
            Optional<String> callerId,
            Optional<LocalDateTime> startDate,
            Optional<LocalDateTime> endDate,
            Optional<Boolean> hasRecording,
            Pageable pageable
    ) {
        logger.debug("Getting calls for tenant {} with filters: status={}, callerId={}, dateRange={}-{}, hasRecording={}",
                tenantId, status, callerId.map(LogMasker::maskPhoneNumber), startDate, endDate, hasRecording);

        // Apply filters in priority order
        if (hasRecording.isPresent() && hasRecording.get()) {
            return callRepository.findCallsWithRecordings(tenantId, pageable);
        }

        if (status.isPresent()) {
            return callRepository.findByTenantIdAndStatusOrderByCreatedAtDesc(
                    tenantId, status.get(), pageable
            );
        }

        if (callerId.isPresent()) {
            return callRepository.findByTenantIdAndCallerIdOrderByCreatedAtDesc(
                    tenantId, callerId.get(), pageable
            );
        }

        if (startDate.isPresent() && endDate.isPresent()) {
            return callRepository.findByTenantIdAndCreatedAtBetweenOrderByCreatedAtDesc(
                    tenantId, startDate.get(), endDate.get(), pageable
            );
        }

        return callRepository.findByTenantIdOrderByCreatedAtDesc(tenantId, pageable);
    }

    /**
     * Gets statistics for tenant calls.
     *
     * @param tenantId the tenant ID
     * @return call statistics
     */
    @Transactional(readOnly = true)
    public CallStatistics getStatistics(UUID tenantId) {
        logger.debug("Getting call statistics for tenant {}", tenantId);

        long totalCalls = callRepository.countByTenantId(tenantId);
        long completedCalls = callRepository.countByTenantIdAndStatus(tenantId, CallStatus.COMPLETED);
        long failedCalls = callRepository.countByTenantIdAndStatus(tenantId, CallStatus.FAILED);
        long noAnswerCalls = callRepository.countByTenantIdAndStatus(tenantId, CallStatus.NO_ANSWER);
        long activeCalls = countActiveCalls(tenantId);

        // Get calls with recording count
        Page<Call> recordingsPage = callRepository.findCallsWithRecordings(tenantId, PageRequest.of(0, 1));
        long callsWithRecording = recordingsPage.getTotalElements();

        Double avgDuration = callRepository.getAverageDuration(tenantId);
        Integer totalDuration = callRepository.getTotalDuration(tenantId);

        // Top callers (limit to top 10)
        List<Object[]> topCallersData = callRepository.findTopCallers(tenantId, PageRequest.of(0, 10));

        logger.debug("Statistics for tenant {}: total={}, completed={}, failed={}, noAnswer={}, active={}, withRecording={}",
                tenantId, totalCalls, completedCalls, failedCalls, noAnswerCalls, activeCalls, callsWithRecording);

        return new CallStatistics(
                totalCalls,
                completedCalls,
                failedCalls,
                noAnswerCalls,
                activeCalls,
                callsWithRecording,
                avgDuration,
                totalDuration,
                topCallersData
        );
    }

    /**
     * Deletes call recording (GDPR compliance).
     * Removes the recording from Twilio's servers before clearing the local DB entry.
     *
     * @param callId the call ID
     * @param tenantId the tenant ID
     * @return Result indicating success or failure
     */
    @Transactional
    @CacheEvict(
            value = "calls",
            key = "#callId + '-' + #tenantId"
    )
    public Result<Void> deleteRecording(UUID callId, UUID tenantId) {
        logger.info("Deleting recording for call {} (tenant {})", callId, tenantId);

        Optional<Call> callOpt = callRepository.findByIdAndTenantId(callId, tenantId);
        if (callOpt.isEmpty()) {
            return Result.failure("Call not found");
        }

        Call call = callOpt.get();
        if (!call.hasRecording()) {
            return Result.failure("Call has no recording");
        }

        // Determine the Recording SID for Twilio deletion
        String recordingSid = call.getRecordingSid();
        if (recordingSid == null) {
            // Fallback: attempt to extract from recording URL (for legacy records without stored SID)
            recordingSid = extractRecordingSidFromUrl(call.getRecordingUrl());
        }

        if (recordingSid != null) {
            // Delete from Twilio — preserve local record on failure so deletion can be retried
            Result<Void> twilioResult = twilioCallManager.deleteRecording(recordingSid);
            if (twilioResult.isFailure()) {
                logger.warn("Failed to delete recording {} from Twilio: {}. Local record preserved for retry.",
                        recordingSid, twilioResult.getError().orElse("Unknown"));
                return twilioResult;
            }
        } else {
            logger.warn("Recording SID unavailable for call {} — performing local-only deletion (graceful degradation for legacy records)", callId);
        }

        call.clearRecording();
        callRepository.save(call);
        evictCallBySidKey(call.getTwilioCallSid().value());

        logger.info("Deleted recording for call {}", callId);
        return Result.success(null);
    }

    private void evictCallByIdKey(UUID callId, UUID tenantId) {
        Cache callsCache = cacheManager.getCache("calls");
        if (callsCache != null) {
            callsCache.evict(callId.toString() + "-" + tenantId.toString());
        }
    }

    private void evictCallBySidKey(String twilioCallSid) {
        Cache callsCache = cacheManager.getCache("calls");
        if (callsCache != null) {
            callsCache.evict(twilioCallSid);
        }
    }

    private String extractRecordingSidFromUrl(String recordingUrl) {
        if (recordingUrl == null || recordingUrl.isBlank()) {
            return null;
        }
        String[] parts = recordingUrl.split("/");
        for (int i = parts.length - 1; i >= 0; i--) {
            String part = parts[i].trim();
            if (part.startsWith("RE")) {
                return part;
            }
        }
        return null;
    }

    /**
     * Returns a time-limited, signed proxy URL for downloading a call recording.
     * <p>
     * The URL is valid for 1 hour and cryptographically bound to the call and tenant.
     * The actual audio is served via {@link #streamRecording(UUID, String)}.
     *
     * @param callId   the call ID
     * @param tenantId the tenant ID
     * @return Result with the proxy URL or error
     */
    @Transactional(readOnly = true)
    public Result<String> getRecordingUrl(UUID callId, UUID tenantId) {
        logger.debug("Getting recording URL for call {} (tenant {})", callId, tenantId);

        Optional<Call> callOpt = callRepository.findByIdAndTenantId(callId, tenantId);
        if (callOpt.isEmpty()) {
            return Result.failure("Call not found");
        }

        Call call = callOpt.get();
        if (!call.hasRecording()) {
            return Result.failure("Call has no recording");
        }

        String recordingSid = call.getRecordingSid();
        if (recordingSid == null) {
            return Result.failure("Recording SID unavailable");
        }

        String token = recordingTokenService.generateToken(callId, tenantId, recordingSid);
        String proxyUrl = twilioProperties.webhookBaseUrl()
                + "/api/telephony/calls/" + callId
                + "/recording/download?token=" + token;

        logger.debug("Generated signed recording URL for call {}", callId);
        return Result.success(proxyUrl);
    }

    /**
     * Validates the recording token and streams the audio bytes from Twilio.
     * <p>
     * Called by the unauthenticated download endpoint; the signed JWT is the sole
     * authorization mechanism.
     *
     * @param callId the call ID from the URL path (must match the token's {@code cid} claim)
     * @param token  the signed JWT issued by {@link #getRecordingUrl(UUID, UUID)}
     * @return Result with MP3 bytes on success, or error on invalid token / Twilio failure
     */
    public Result<byte[]> streamRecording(UUID callId, String token) {
        try {
            Claims claims = recordingTokenService.validateAndExtract(token);

            String tokenCallId = claims.get("cid", String.class);
            if (!callId.toString().equals(tokenCallId)) {
                logger.warn("Recording token call ID mismatch: path={}, token={}", callId, tokenCallId);
                return Result.failure("Invalid or expired recording token");
            }

            String recordingSid = claims.get("rid", String.class);
            return twilioCallManager.downloadRecording(recordingSid);

        } catch (RecordingTokenException e) {
            logger.warn("Invalid recording token for call {}: {}", callId, e.getMessage());
            return Result.failure("Invalid or expired recording token");
        }
    }
}
