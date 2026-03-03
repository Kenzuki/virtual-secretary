package com.worksphere.secretary.telephony.application;

import com.worksphere.secretary.conversation.application.ConversationApplicationService;
import com.worksphere.secretary.conversation.domain.model.CallerId;
import com.worksphere.secretary.conversation.domain.model.Conversation;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.config.TwilioProperties;
import com.worksphere.secretary.telephony.domain.model.CallStatus;
import com.worksphere.secretary.telephony.domain.model.TenantPhoneNumber;
import com.worksphere.secretary.telephony.domain.model.TwilioCallSid;
import com.worksphere.secretary.telephony.domain.service.TwiMLGenerator;
import com.worksphere.secretary.telephony.infrastructure.logging.LogMasker;
import com.worksphere.secretary.telephony.infrastructure.security.MediaStreamTokenService;
import com.worksphere.secretary.telephony.repository.TenantPhoneNumberRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Application service for processing Twilio webhooks.
 * <p>
 * Handles incoming call webhooks, status callbacks, and recording callbacks.
 */
@Service
public class TwilioWebhookService {

    private static final Logger logger = LoggerFactory.getLogger(TwilioWebhookService.class);

    private final CallService callService;
    private final TwiMLGenerator twimlGenerator;
    private final TwilioProperties twilioProperties;
    private final ConversationApplicationService conversationService;
    private final TenantPhoneNumberRepository tenantPhoneNumberRepository;
    private final MediaStreamTokenService mediaStreamTokenService;

    public TwilioWebhookService(
            CallService callService,
            TwiMLGenerator twimlGenerator,
            TwilioProperties twilioProperties,
            ConversationApplicationService conversationService,
            TenantPhoneNumberRepository tenantPhoneNumberRepository,
            MediaStreamTokenService mediaStreamTokenService
    ) {
        this.callService = callService;
        this.twimlGenerator = twimlGenerator;
        this.twilioProperties = twilioProperties;
        this.conversationService = conversationService;
        this.tenantPhoneNumberRepository = tenantPhoneNumberRepository;
        this.mediaStreamTokenService = mediaStreamTokenService;
    }

    /**
     * Handles an incoming call webhook from Twilio.
     * <p>
     * This method:
     * 1. Creates a Call entity
     * 2. Creates a Conversation
     * 3. Links the Call to the Conversation
     * 4. Returns TwiML response
     *
     * @param params Twilio webhook parameters
     * @return Result with TwiML response or error
     */
    @Transactional
    public Result<String> handleIncomingCall(Map<String, String> params) {
        try {
            String callSid = params.get("CallSid");
            String from = params.get("From");
            String to = params.get("To");

            logger.info("Processing incoming call: CallSid={}, From={}, To={}", callSid,
                    LogMasker.maskPhoneNumber(from), LogMasker.maskPhoneNumber(to));

            // 1. Resolve tenant from registered phone number
            Optional<UUID> tenantIdOpt = extractTenantIdFromNumber(to);

            // Fallback: Twilio Client calls have empty To, route by ApplicationSid
            if (tenantIdOpt.isEmpty()) {
                String applicationSid = params.get("ApplicationSid");
                if (applicationSid != null && !applicationSid.isBlank()) {
                    tenantIdOpt = extractTenantIdFromApplicationSid(applicationSid);
                }
            }

            if (tenantIdOpt.isEmpty()) {
                logger.warn("Rejecting call to unknown number: CallSid={}, To={}", callSid,
                        LogMasker.maskPhoneNumber(to));
                return Result.success(twimlGenerator.generateErrorResponse(
                        "Przepraszamy, ten numer nie jest obsługiwany."));
            }
            UUID tenantId = tenantIdOpt.get();

            // 2. Create Call entity
            callService.createIncomingCall(
                    tenantId,
                    TwilioCallSid.of(callSid),
                    CallerId.of(from)
            );

            // 3. Create Conversation
            logger.debug("Starting conversation for call {}", callSid);
            Conversation conversation = conversationService.startConversation(tenantId, CallerId.of(from));

            // 4. Link Call to Conversation
            Result<Void> linkResult = callService.linkConversation(TwilioCallSid.of(callSid), conversation.getId());
            if (linkResult.isFailure()) {
                logger.error("Failed to link call {} to conversation: {}", callSid, linkResult.getError().orElse("Unknown"));
                return Result.failure("Failed to link call to conversation: " + linkResult.getError().orElse("Unknown"));
            }

            // 5. Generate TwiML response
            String twiml;
            if (twilioProperties.mediaStreaming().enabled()) {
                String streamUrl = twilioProperties.getMediaStreamWebSocketUrl();
                String streamToken = mediaStreamTokenService.generateStreamToken(callSid);
                twiml = twimlGenerator.generateStreamResponse(streamUrl, streamToken);
                logger.debug("Using media streaming for call {}", callSid);
            } else {
                twiml = twimlGenerator.generateIncomingCallResponse(
                        callSid,
                        twilioProperties.getStatusCallbackUrl()
                );
                logger.debug("Using regular call flow for call {}", callSid);
            }

            logger.info("Successfully processed incoming call {} and created conversation {}",
                    callSid, conversation.getId());

            return Result.success(twiml);

        } catch (IllegalArgumentException e) {
            logger.error("Invalid parameters for incoming call", e);
            return Result.failure("Invalid call parameters: " + e.getMessage());
        } catch (Exception e) {
            logger.error("Failed to process incoming call", e);
            return Result.failure("Internal error processing call: " + e.getMessage());
        }
    }

    /**
     * Handles a status callback webhook from Twilio.
     * <p>
     * This is called asynchronously to avoid blocking Twilio.
     * Twilio expects a quick 200 OK response.
     *
     * @param params Twilio webhook parameters
     */
    @Async
    @Transactional
    public void handleStatusCallback(Map<String, String> params) {
        try {
            String callSid = params.get("CallSid");
            String statusStr = params.get("CallStatus");
            String durationStr = params.get("CallDuration");

            logger.info("Processing status callback: CallSid={}, Status={}, Duration={}",
                    callSid, statusStr, durationStr);

            if (callSid == null || statusStr == null) {
                logger.warn("Missing required parameters in status callback");
                return;
            }

            // Parse status
            CallStatus status = parseCallStatus(statusStr);
            if (status == null) {
                logger.warn("Unknown call status: {}", statusStr);
                return;
            }

            // Parse duration
            Integer duration = null;
            if (durationStr != null && !durationStr.isBlank()) {
                try {
                    duration = Integer.parseInt(durationStr);
                } catch (NumberFormatException e) {
                    logger.warn("Invalid duration value: {}", durationStr);
                }
            }

            // Update call status
            Result<Void> statusResult = callService.updateCallStatus(
                    TwilioCallSid.of(callSid),
                    status,
                    duration
            );
            if (statusResult.isFailure()) {
                logger.warn("Failed to update call {} status: {}", callSid, statusResult.getError().orElse("Unknown"));
            }

            logger.info("Successfully processed status callback for call {}", callSid);

        } catch (Exception e) {
            logger.error("Failed to process status callback", e);
            // Don't throw - this is async and we don't want to fail the webhook
        }
    }

    /**
     * Handles a recording status callback webhook from Twilio.
     * <p>
     * This is called asynchronously.
     *
     * @param params Twilio webhook parameters
     */
    @Async
    @Transactional
    public void handleRecordingStatus(Map<String, String> params) {
        try {
            String callSid = params.get("CallSid");
            String recordingSid = params.get("RecordingSid");
            String recordingUrl = params.get("RecordingUrl");
            String durationStr = params.get("RecordingDuration");

            logger.info("Processing recording status: CallSid={}, RecordingSid={}, URL={}",
                    callSid, recordingSid, recordingUrl);

            if (callSid == null || recordingUrl == null) {
                logger.warn("Missing required parameters in recording status callback");
                return;
            }

            // Parse duration
            int duration = 0;
            if (durationStr != null && !durationStr.isBlank()) {
                try {
                    duration = Integer.parseInt(durationStr);
                } catch (NumberFormatException e) {
                    logger.warn("Invalid recording duration value: {}", durationStr);
                }
            }

            // Attach recording to call
            Result<Void> recordingResult = callService.attachRecording(
                    TwilioCallSid.of(callSid),
                    recordingUrl,
                    duration,
                    recordingSid
            );
            if (recordingResult.isFailure()) {
                logger.warn("Failed to attach recording to call {}: {}", callSid, recordingResult.getError().orElse("Unknown"));
            }

            logger.info("Successfully processed recording status for call {}", callSid);

        } catch (Exception e) {
            logger.error("Failed to process recording status callback", e);
            // Don't throw - this is async
        }
    }

    private Optional<UUID> extractTenantIdFromApplicationSid(String applicationSid) {
        return tenantPhoneNumberRepository
                .findActiveByApplicationSid(applicationSid)
                .map(TenantPhoneNumber::getTenantId);
    }

    /**
     * Resolves the tenant ID for an incoming call based on the dialed phone number.
     * <p>
     * Only active, registered numbers are accepted. Unknown or inactive numbers
     * return an empty Optional so the caller can issue a graceful rejection TwiML.
     *
     * @param phoneNumber the dialed E.164 number (Twilio "To" parameter)
     * @return Optional tenant UUID, or empty if the number is not registered / active
     */
    private Optional<UUID> extractTenantIdFromNumber(String phoneNumber) {
        if (phoneNumber == null || phoneNumber.isBlank()) {
            logger.warn("Incoming call has no 'To' phone number");
            return Optional.empty();
        }
        Optional<UUID> tenantId = tenantPhoneNumberRepository.findTenantIdByActivePhoneNumber(phoneNumber);
        if (tenantId.isEmpty()) {
            logger.warn("Incoming call to unregistered or inactive number: {}", LogMasker.maskPhoneNumber(phoneNumber));
        }
        return tenantId;
    }

    /**
     * Parses a Twilio call status string to CallStatus enum.
     *
     * @param statusStr the status string from Twilio
     * @return CallStatus enum or null if unknown
     */
    private CallStatus parseCallStatus(String statusStr) {
        if (statusStr == null || statusStr.isBlank()) {
            return null;
        }

        // Twilio uses lowercase with hyphens, we use uppercase with underscores
        return switch (statusStr.toLowerCase()) {
            case "initiated", "ringing" -> CallStatus.INITIATED;
            case "in-progress", "answered" -> CallStatus.IN_PROGRESS;
            case "completed" -> CallStatus.COMPLETED;
            case "failed", "busy" -> CallStatus.FAILED;
            case "no-answer" -> CallStatus.NO_ANSWER;
            default -> null;
        };
    }
}
