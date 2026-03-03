package com.worksphere.secretary.telephony.infrastructure.security;

import com.twilio.security.RequestValidator;
import com.worksphere.secretary.telephony.config.TwilioProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Validates Twilio webhook signatures to ensure requests are authentic.
 * <p>
 * Twilio signs all webhook requests with a signature in the X-Twilio-Signature header.
 * This validator checks that signature to prevent spoofed requests.
 */
@Component
public class TwilioSignatureValidator {

    private static final Logger logger = LoggerFactory.getLogger(TwilioSignatureValidator.class);

    private final TwilioProperties twilioProperties;
    private final RequestValidator requestValidator;

    public TwilioSignatureValidator(TwilioProperties twilioProperties) {
        this.twilioProperties = twilioProperties;
        this.requestValidator = new RequestValidator(twilioProperties.authToken());
    }

    /**
     * Validates a Twilio webhook request signature.
     *
     * @param url the full URL of the webhook endpoint
     * @param params the request parameters from Twilio
     * @param signature the X-Twilio-Signature header value
     * @return true if signature is valid, false otherwise
     */
    public boolean validate(String url, Map<String, String> params, String signature) {
        if (!twilioProperties.enableSignatureValidation()) {
            logger.debug("Signature validation is disabled in configuration");
            return true;
        }

        if (signature == null || signature.isBlank()) {
            logger.warn("Missing X-Twilio-Signature header");
            return false;
        }

        if (url == null || url.isBlank()) {
            logger.warn("Missing URL for signature validation");
            return false;
        }

        try {
            boolean isValid = requestValidator.validate(url, params, signature);
            String urlForLogging = url.contains("?") ? url.substring(0, url.indexOf('?')) : url;

            if (!isValid) {
                logger.warn("Invalid Twilio signature for URL: {}", urlForLogging);
            } else {
                logger.debug("Valid Twilio signature for URL: {}", urlForLogging);
            }

            return isValid;
        } catch (Exception e) {
            logger.error("Error validating Twilio signature", e);
            return false;
        }
    }

    /**
     * Checks if signature validation is enabled.
     *
     * @return true if enabled
     */
    public boolean isValidationEnabled() {
        return twilioProperties.enableSignatureValidation();
    }
}
