package com.worksphere.secretary.telephony.application;

import com.worksphere.secretary.conversation.domain.model.CallerId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.domain.model.*;
import com.worksphere.secretary.telephony.repository.CallRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    public CallService(CallRepository callRepository) {
        this.callRepository = callRepository;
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
    public Call createIncomingCall(
            UUID tenantId,
            TwilioCallSid twilioCallSid,
            CallerId callerId
    ) {
        logger.info("Creating incoming call for tenant {} from caller {}", tenantId, callerId);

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

        // TODO (Stage 5.2): Publish domain events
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
    public void updateCallStatus(
            TwilioCallSid twilioCallSid,
            CallStatus status,
            Integer duration
    ) {
        logger.info("Updating call {} to status {} with duration {}", twilioCallSid, status, duration);

        Call call = callRepository.findByTwilioCallSid(twilioCallSid.value())
                .orElseThrow(() -> {
                    logger.error("Call not found for Twilio SID: {}", twilioCallSid);
                    return new IllegalArgumentException("Call not found: " + twilioCallSid);
                });

        Result<Call> result;
        switch (status) {
            case IN_PROGRESS -> result = call.answer();
            case COMPLETED -> result = call.end(CallDuration.ofSeconds(duration != null ? duration : 0));
            case FAILED, NO_ANSWER -> result = call.fail("Call " + status.name().toLowerCase().replace('_', ' '));
            default -> {
                logger.warn("Unexpected status update: {} for call {}", status, twilioCallSid);
                return;
            }
        }

        if (result.isFailure()) {
            logger.error("Failed to update call {} status: {}", twilioCallSid, result.getError().orElse("Unknown"));
            throw new IllegalStateException("Failed to update call status: " + result.getError().orElse("Unknown"));
        }

        callRepository.save(call);

        // TODO (Stage 5.2): Publish domain events
        call.clearDomainEvents();

        logger.info("Updated call {} to status {}", twilioCallSid, status);
    }

    /**
     * Attaches recording information to a call.
     *
     * @param twilioCallSid the Twilio Call SID
     * @param recordingUrl the URL of the recording
     * @param durationSeconds the duration in seconds
     */
    @Transactional
    public void attachRecording(
            TwilioCallSid twilioCallSid,
            String recordingUrl,
            int durationSeconds
    ) {
        logger.info("Attaching recording to call {}: {} ({}s)", twilioCallSid, recordingUrl, durationSeconds);

        Call call = callRepository.findByTwilioCallSid(twilioCallSid.value())
                .orElseThrow(() -> {
                    logger.error("Call not found for Twilio SID: {}", twilioCallSid);
                    return new IllegalArgumentException("Call not found: " + twilioCallSid);
                });

        call.attachRecording(recordingUrl, durationSeconds);
        callRepository.save(call);

        logger.info("Attached recording to call {}", twilioCallSid);
    }

    /**
     * Links a call to a conversation.
     *
     * @param twilioCallSid the Twilio Call SID
     * @param conversationId the conversation ID
     */
    @Transactional
    public void linkConversation(TwilioCallSid twilioCallSid, UUID conversationId) {
        logger.info("Linking call {} to conversation {}", twilioCallSid, conversationId);

        Call call = callRepository.findByTwilioCallSid(twilioCallSid.value())
                .orElseThrow(() -> {
                    logger.error("Call not found for Twilio SID: {}", twilioCallSid);
                    return new IllegalArgumentException("Call not found: " + twilioCallSid);
                });

        call.linkConversation(conversationId);
        callRepository.save(call);

        logger.info("Linked call {} to conversation {}", twilioCallSid, conversationId);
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
}
