package com.worksphere.secretary.telephony.config;

import com.fasterxml.jackson.annotation.JsonIgnore;
import org.jspecify.annotations.NonNull;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Objects;

/**
 * Configuration properties for Twilio integration.
 */
@ConfigurationProperties(prefix = "telephony.twilio")
public record TwilioProperties(
        @JsonIgnore String accountSid,
        @JsonIgnore String authToken,
        String phoneNumber,
        String webhookBaseUrl,
        boolean enableSignatureValidation,
        Recording recording,
        MediaStreaming mediaStreaming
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
            recording = new Recording(true, 3600, 3600);
        }

        // Provide default for media streaming if null.
        // Token validation disabled in the default to avoid requiring a secret when no config is provided.
        if (mediaStreaming == null) {
            mediaStreaming = new MediaStreaming(true, 1000, 20, false, null, 300);
        }
    }

    /**
     * Recording configuration.
     */
    public record Recording(
            boolean enabled,
            int maxDurationSeconds,
            int tokenTtlSeconds
    ) {
        public Recording {
            if (maxDurationSeconds <= 0) {
                maxDurationSeconds = 3600; // 1 hour default
            }
            if (tokenTtlSeconds <= 0) {
                tokenTtlSeconds = 3600; // 1 hour default
            }
        }
    }

    /**
     * Media streaming configuration.
     */
    public record MediaStreaming(
            boolean enabled,
            int bufferSize,
            int audioSendIntervalMs,
            boolean enableStreamTokenValidation,
            String streamTokenSecret,
            int streamTokenTtlSeconds
    ) {
        public MediaStreaming {
            if (bufferSize <= 0) {
                bufferSize = 1000; // Default buffer size
            }
            if (audioSendIntervalMs <= 0) {
                audioSendIntervalMs = 20; // 50 Hz default
            }
            if (enableStreamTokenValidation && (streamTokenSecret == null || streamTokenSecret.isBlank())) {
                throw new IllegalArgumentException(
                    "telephony.twilio.media-streaming.stream-token-secret must be configured" +
                    " when stream token validation is enabled");
            }
            if (streamTokenTtlSeconds <= 0) {
                streamTokenTtlSeconds = 300; // 5 minutes default
            }
        }

        @Override
        public @NonNull String toString() {
            return "MediaStreaming[" +
                    "enabled=" + enabled +
                    ", bufferSize=" + bufferSize +
                    ", audioSendIntervalMs=" + audioSendIntervalMs +
                    ", enableStreamTokenValidation=" + enableStreamTokenValidation +
                    ", streamTokenSecret='" + (streamTokenSecret != null ? "***" : "null") + "'" +
                    ", streamTokenTtlSeconds=" + streamTokenTtlSeconds +
                    ']';
        }
    }

    @Override
    public @NonNull String toString() {
        return "TwilioProperties[" +
                "accountSid='" + (accountSid != null ? "***" : "null") + "'" +
                ", authToken='" + (authToken != null ? "***" : "null") + "'" +
                ", phoneNumber='" + phoneNumber + "'" +
                ", webhookBaseUrl='" + webhookBaseUrl + "'" +
                ", enableSignatureValidation=" + enableSignatureValidation +
                ", recording=" + recording +
                ", mediaStreaming=" + mediaStreaming +
                ']';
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

    /**
     * Returns the WebSocket URL for media streaming.
     * Converts HTTP(S) URL to WS(S) protocol.
     */
    public String getMediaStreamWebSocketUrl() {
        String wsUrl = webhookBaseUrl
                .replace("https://", "wss://")
                .replace("http://", "ws://");
        return wsUrl + "/api/telephony/media-stream";
    }
}
