package com.worksphere.secretary.telephony.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Objects;

/**
 * Configuration properties for Twilio integration.
 */
@ConfigurationProperties(prefix = "telephony.twilio")
public record TwilioProperties(
        String accountSid,
        String authToken,
        String phoneNumber,
        String webhookBaseUrl,
        boolean enableSignatureValidation,
        Recording recording
) {
    public TwilioProperties {
        Objects.requireNonNull(accountSid, "Twilio Account SID must be configured");
        Objects.requireNonNull(authToken, "Twilio Auth Token must be configured");
        Objects.requireNonNull(phoneNumber, "Twilio Phone Number must be configured");
        Objects.requireNonNull(webhookBaseUrl, "Webhook base URL must be configured");

        if (accountSid.isBlank()) {
            throw new IllegalArgumentException("Twilio Account SID cannot be blank");
        }
        if (authToken.isBlank()) {
            throw new IllegalArgumentException("Twilio Auth Token cannot be blank");
        }
        if (phoneNumber.isBlank()) {
            throw new IllegalArgumentException("Twilio Phone Number cannot be blank");
        }
        if (webhookBaseUrl.isBlank()) {
            throw new IllegalArgumentException("Webhook base URL cannot be blank");
        }

        // Provide default for recording if null
        if (recording == null) {
            recording = new Recording(true, 3600);
        }
    }

    /**
     * Recording configuration.
     */
    public record Recording(
            boolean enabled,
            int maxDurationSeconds
    ) {
        public Recording {
            if (maxDurationSeconds <= 0) {
                maxDurationSeconds = 3600; // 1 hour default
            }
        }
    }

    /**
     * Returns the URL for the incoming call webhook.
     */
    public String getIncomingCallWebhookUrl() {
        return webhookBaseUrl + "/api/telephony/webhooks/incoming-call";
    }

    /**
     * Returns the URL for the status callback webhook.
     */
    public String getStatusCallbackUrl() {
        return webhookBaseUrl + "/api/telephony/webhooks/status";
    }

    /**
     * Returns the URL for the recording status callback webhook.
     */
    public String getRecordingStatusCallbackUrl() {
        return webhookBaseUrl + "/api/telephony/webhooks/recording-status";
    }
}
