package com.worksphere.secretary.api.telephony;

import com.worksphere.secretary.telephony.application.CallEscalationService;
import com.worksphere.secretary.telephony.config.TwilioProperties;
import com.worksphere.secretary.telephony.domain.model.EscalationSession;
import com.worksphere.secretary.telephony.domain.service.TwiMLGenerator;
import com.worksphere.secretary.tenant.domain.TenantConfiguration;
import com.worksphere.secretary.tenant.infrastructure.persistence.TenantRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.Objects;
import java.util.UUID;

/**
 * REST controller for escalation TwiML generation.
 * <p>
 * Provides webhook endpoints that return TwiML responses for different escalation strategies.
 * These endpoints are called by Twilio during call escalation to get instructions on what to do.
 */
@RestController
@RequestMapping("/api/telephony/escalation")
public class EscalationTwiMLController {

    private static final Logger logger = LoggerFactory.getLogger(EscalationTwiMLController.class);
    private static final int MAX_VOICEMAIL_LENGTH_SECONDS = 120;
    private static final int MAX_MESSAGE_LENGTH_SECONDS = 120;

    private final TwiMLGenerator twimlGenerator;
    private final CallEscalationService escalationService;
    private final TenantRepository tenantRepository;
    private final TwilioProperties twilioProperties;

    public EscalationTwiMLController(
            TwiMLGenerator twimlGenerator,
            CallEscalationService escalationService,
            TenantRepository tenantRepository,
            TwilioProperties twilioProperties
    ) {
        this.twimlGenerator = Objects.requireNonNull(twimlGenerator);
        this.escalationService = Objects.requireNonNull(escalationService);
        this.tenantRepository = Objects.requireNonNull(tenantRepository);
        this.twilioProperties = Objects.requireNonNull(twilioProperties);
    }

    /**
     * Generates TwiML for dialing a phone number (transfer strategy).
     * <p>
     * Returns TwiML that:
     * 1. Says "Connecting to our agent"
     * 2. Dials the configured transfer number
     * 3. Falls back to voicemail if no answer
     *
     * @param sessionId the escalation session ID
     * @return TwiML XML response
     */
    @PostMapping(value = "/{sessionId}/dial", produces = MediaType.APPLICATION_XML_VALUE)
    public String generateDialTwiML(@PathVariable UUID sessionId) {
        logger.info("Generating dial TwiML for escalation session {}", sessionId);

        try {
            EscalationSession session = escalationService.getEscalationSession(sessionId)
                    .orElseThrow(() -> new IllegalArgumentException("Escalation session not found"));

            String targetNumber = session.getTargetNumber();
            if (targetNumber == null || targetNumber.isBlank()) {
                logger.error("No target number in escalation session {}", sessionId);
                return twimlGenerator.generateErrorResponse(
                        "Przepraszamy, nie mogliśmy połączyć. Spróbuj ponownie później."
                );
            }

            // Build URLs
            String webhookBaseUrl = twilioProperties.webhookBaseUrl();
            String actionUrl = String.format("%s/api/telephony/escalation/%s/completed",
                    webhookBaseUrl, sessionId);
            String voicemailUrl = String.format("%s/api/telephony/escalation/%s/voicemail",
                    webhookBaseUrl, sessionId);

            // Get caller ID override (use Twilio number)
            String callerIdOverride = twilioProperties.phoneNumber();

            return twimlGenerator.generateDialTwiML(
                    targetNumber,
                    callerIdOverride,
                    actionUrl,
                    voicemailUrl
            );

        } catch (Exception e) {
            logger.error("Error generating dial TwiML for session {}", sessionId, e);
            return twimlGenerator.generateErrorResponse(
                    "Przepraszamy, wystąpił błąd podczas łączenia."
            );
        }
    }

    /**
     * Generates TwiML for voicemail recording.
     * <p>
     * Returns TwiML that:
     * 1. Plays custom greeting (or default)
     * 2. Records voicemail (max 2 minutes)
     * 3. Calls callback when done
     *
     * @param sessionId the escalation session ID
     * @return TwiML XML response
     */
    @PostMapping(value = "/{sessionId}/voicemail", produces = MediaType.APPLICATION_XML_VALUE)
    public String generateVoicemailTwiML(@PathVariable UUID sessionId) {
        logger.info("Generating voicemail TwiML for escalation session {}", sessionId);

        try {
            EscalationSession session = escalationService.getEscalationSession(sessionId)
                    .orElseThrow(() -> new IllegalArgumentException("Escalation session not found"));

            // Get custom greeting from tenant config
            TenantConfiguration tenant = tenantRepository.findById(session.getTenantId())
                    .orElseThrow(() -> new IllegalArgumentException("Tenant not found"));

            String greeting = null;
            if (tenant.getEscalationPolicy() != null) {
                greeting = tenant.getEscalationPolicy().getVoicemailGreeting();
            }

            // Build callback URL
            String webhookBaseUrl = twilioProperties.webhookBaseUrl();
            String callbackUrl = String.format("%s/api/telephony/escalation/%s/recording-completed",
                    webhookBaseUrl, sessionId);

            return twimlGenerator.generateVoicemailTwiML(
                    greeting,
                    MAX_VOICEMAIL_LENGTH_SECONDS,
                    callbackUrl
            );

        } catch (Exception e) {
            logger.error("Error generating voicemail TwiML for session {}", sessionId, e);
            return twimlGenerator.generateErrorResponse(
                    "Przepraszamy, nie możemy przyjąć wiadomości w tej chwili."
            );
        }
    }

    /**
     * Generates TwiML for message recording (take message strategy).
     * <p>
     * Similar to voicemail but with different prompt.
     *
     * @param sessionId the escalation session ID
     * @return TwiML XML response
     */
    @PostMapping(value = "/{sessionId}/message", produces = MediaType.APPLICATION_XML_VALUE)
    public String generateMessageTwiML(@PathVariable UUID sessionId) {
        logger.info("Generating message TwiML for escalation session {}", sessionId);

        try {
            // Build callback URL
            String webhookBaseUrl = twilioProperties.webhookBaseUrl();
            String callbackUrl = String.format("%s/api/telephony/escalation/%s/recording-completed",
                    webhookBaseUrl, sessionId);

            String prompt = "Proszę zostawić wiadomość. Skontaktujemy się tak szybko jak to możliwe.";

            return twimlGenerator.generateMessageRecordingTwiML(
                    prompt,
                    MAX_MESSAGE_LENGTH_SECONDS,
                    callbackUrl
            );

        } catch (Exception e) {
            logger.error("Error generating message TwiML for session {}", sessionId, e);
            return twimlGenerator.generateErrorResponse(
                    "Przepraszamy, nie możemy przyjąć wiadomości w tej chwili."
            );
        }
    }

    /**
     * Callback endpoint for dial completion.
     * <p>
     * Called by Twilio when the dial completes (answered, busy, no-answer, etc.).
     *
     * @param sessionId the escalation session ID
     * @param dialCallStatus the status of the dial attempt
     * @return empty TwiML (Twilio requirement)
     */
    @PostMapping(value = "/{sessionId}/completed", produces = MediaType.APPLICATION_XML_VALUE)
    public String handleDialCompleted(
            @PathVariable UUID sessionId,
            @RequestParam(required = false) String dialCallStatus
    ) {
        logger.info("Dial completed for escalation session {} with status: {}", sessionId, dialCallStatus);

        try {
            if ("completed".equalsIgnoreCase(dialCallStatus) || "answered".equalsIgnoreCase(dialCallStatus)) {
                // Transfer was successful
                escalationService.completeEscalationSession(sessionId, null);
            } else {
                // Transfer failed (busy, no-answer, failed)
                String reason = String.format("Dial failed with status: %s", dialCallStatus);
                escalationService.failEscalationSession(sessionId, reason);
            }
        } catch (Exception e) {
            logger.error("Error handling dial completion for session {}", sessionId, e);
        }

        // Return empty response (required by Twilio)
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?><Response></Response>";
    }

    /**
     * Callback endpoint for recording completion.
     * <p>
     * Called by Twilio when a voicemail/message recording is complete.
     *
     * @param sessionId the escalation session ID
     * @param recordingUrl the URL of the recording
     * @param recordingStatus the status of the recording
     * @return empty TwiML (Twilio requirement)
     */
    @PostMapping(value = "/{sessionId}/recording-completed", produces = MediaType.APPLICATION_XML_VALUE)
    public String handleRecordingCompleted(
            @PathVariable UUID sessionId,
            @RequestParam(required = false) String recordingUrl,
            @RequestParam(required = false) String recordingStatus
    ) {
        logger.info("Recording completed for escalation session {} with status: {} (URL: {})",
                sessionId, recordingStatus, recordingUrl);

        try {
            if ("completed".equalsIgnoreCase(recordingStatus)) {
                escalationService.completeEscalationSession(sessionId, recordingUrl);
            } else {
                String reason = String.format("Recording failed with status: %s", recordingStatus);
                escalationService.failEscalationSession(sessionId, reason);
            }
        } catch (Exception e) {
            logger.error("Error handling recording completion for session {}", sessionId, e);
        }

        // Return empty response (required by Twilio)
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?><Response></Response>";
    }

}
