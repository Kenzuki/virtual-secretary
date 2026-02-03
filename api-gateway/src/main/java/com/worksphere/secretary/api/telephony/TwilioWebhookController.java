package com.worksphere.secretary.api.telephony;

import com.twilio.twiml.VoiceResponse;
import com.twilio.twiml.voice.Hangup;
import com.twilio.twiml.voice.Say;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.application.TwilioWebhookService;
import com.worksphere.secretary.telephony.config.TwilioProperties;
import com.worksphere.secretary.telephony.infrastructure.security.TwilioSignatureValidator;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * REST controller for Twilio webhook endpoints.
 * <p>
 * This controller handles:
 * - Incoming call webhooks
 * - Call status callbacks
 * - Recording status callbacks
 */
@RestController
@RequestMapping("/api/telephony/webhooks")
public class TwilioWebhookController {

    private static final Logger logger = LoggerFactory.getLogger(TwilioWebhookController.class);

    private final TwilioWebhookService webhookService;
    private final TwilioSignatureValidator signatureValidator;
    private final TwilioProperties twilioProperties;

    public TwilioWebhookController(
            TwilioWebhookService webhookService,
            TwilioSignatureValidator signatureValidator,
            TwilioProperties twilioProperties
    ) {
        this.webhookService = webhookService;
        this.signatureValidator = signatureValidator;
        this.twilioProperties = twilioProperties;
    }

    /**
     * Webhook endpoint for incoming calls.
     * <p>
     * Twilio calls this endpoint when a call arrives at the configured phone number.
     * Must respond with TwiML within 15 seconds.
     *
     * @param twilioParams all parameters from Twilio
     * @param signature the X-Twilio-Signature header
     * @param request the HTTP request
     * @return TwiML response
     */
    @PostMapping(value = "/incoming-call", produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> handleIncomingCall(
            @RequestParam Map<String, String> twilioParams,
            @RequestHeader(value = "X-Twilio-Signature", required = false) String signature,
            HttpServletRequest request
    ) {
        logger.info("Incoming call webhook: CallSid={}, From={}, To={}",
                twilioParams.get("CallSid"),
                twilioParams.get("From"),
                twilioParams.get("To")
        );

        // Validate Twilio signature
        if (twilioProperties.enableSignatureValidation()) {
            String url = getFullURL(request);
            if (!signatureValidator.validate(url, twilioParams, signature)) {
                logger.warn("Invalid Twilio signature for incoming call from IP: {}",
                        request.getRemoteAddr());
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(generateErrorTwiML("Unauthorized"));
            }
        }

        // Process webhook
        Result<String> result = webhookService.handleIncomingCall(twilioParams);

        if (result.isFailure()) {
            logger.error("Failed to process incoming call: {}", result.getError().orElse("Unknown"));
            String errorTwiML = generateErrorTwiML("Przepraszamy, wystąpił błąd. Spróbuj ponownie później.");
            return ResponseEntity.ok(errorTwiML);
        }

        String twiml = result.getValue().orElseThrow();
        logger.debug("Returning TwiML response for incoming call");
        return ResponseEntity.ok(twiml);
    }

    /**
     * Webhook endpoint for call status callbacks.
     * <p>
     * Twilio sends status updates here as the call progresses.
     * This endpoint responds quickly and processes asynchronously.
     *
     * @param twilioParams all parameters from Twilio
     * @param signature the X-Twilio-Signature header
     * @param request the HTTP request
     * @return 200 OK
     */
    @PostMapping("/status")
    public ResponseEntity<Void> handleStatusCallback(
            @RequestParam Map<String, String> twilioParams,
            @RequestHeader(value = "X-Twilio-Signature", required = false) String signature,
            HttpServletRequest request
    ) {
        logger.info("Status callback: CallSid={}, CallStatus={}",
                twilioParams.get("CallSid"),
                twilioParams.get("CallStatus")
        );

        // Validate signature
        if (twilioProperties.enableSignatureValidation()) {
            String url = getFullURL(request);
            if (!signatureValidator.validate(url, twilioParams, signature)) {
                logger.warn("Invalid Twilio signature for status callback from IP: {}",
                        request.getRemoteAddr());
                return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
            }
        }

        // Process status update asynchronously
        webhookService.handleStatusCallback(twilioParams);

        // Respond quickly to Twilio
        return ResponseEntity.ok().build();
    }

    /**
     * Webhook endpoint for recording status callbacks.
     * <p>
     * Twilio sends recording information here after a recording completes.
     *
     * @param twilioParams all parameters from Twilio
     * @param signature the X-Twilio-Signature header
     * @param request the HTTP request
     * @return 200 OK
     */
    @PostMapping("/recording-status")
    public ResponseEntity<Void> handleRecordingStatus(
            @RequestParam Map<String, String> twilioParams,
            @RequestHeader(value = "X-Twilio-Signature", required = false) String signature,
            HttpServletRequest request
    ) {
        logger.info("Recording status: CallSid={}, RecordingSid={}, RecordingUrl={}",
                twilioParams.get("CallSid"),
                twilioParams.get("RecordingSid"),
                twilioParams.get("RecordingUrl")
        );

        // Validate signature
        if (twilioProperties.enableSignatureValidation()) {
            String url = getFullURL(request);
            if (!signatureValidator.validate(url, twilioParams, signature)) {
                logger.warn("Invalid Twilio signature for recording status from IP: {}",
                        request.getRemoteAddr());
                return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
            }
        }

        // Process recording status asynchronously
        webhookService.handleRecordingStatus(twilioParams);

        // Respond quickly to Twilio
        return ResponseEntity.ok().build();
    }

    /**
     * Health check endpoint for Twilio webhook configuration.
     *
     * @return 200 OK with message
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> healthCheck() {
        return ResponseEntity.ok(Map.of(
                "status", "healthy",
                "service", "twilio-webhooks",
                "signatureValidation", String.valueOf(twilioProperties.enableSignatureValidation())
        ));
    }

    /**
     * Constructs the full URL including query parameters.
     * Required for Twilio signature validation.
     *
     * @param request the HTTP request
     * @return full URL as string
     */
    private String getFullURL(HttpServletRequest request) {
        StringBuffer requestURL = request.getRequestURL();
        String queryString = request.getQueryString();

        if (queryString == null) {
            return requestURL.toString();
        } else {
            return requestURL.append('?').append(queryString).toString();
        }
    }

    /**
     * Generates an error TwiML response.
     *
     * @param errorMessage the error message to speak
     * @return TwiML XML string
     */
    private String generateErrorTwiML(String errorMessage) {
        try {
            VoiceResponse response = new VoiceResponse.Builder()
                    .say(new Say.Builder(errorMessage)
                            .language(Say.Language.PL_PL)
                            .voice(Say.Voice.WOMAN)
                            .build())
                    .hangup(new Hangup.Builder().build())
                    .build();

            return response.toXml();
        } catch (Exception e) {
            logger.error("Failed to generate error TwiML", e);
            // Fallback to minimal TwiML
            return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>" +
                    "<Response><Say language=\"pl-PL\">Przepraszamy</Say><Hangup/></Response>";
        }
    }
}
