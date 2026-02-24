package com.worksphere.secretary.telephony.config;

import com.fasterxml.jackson.annotation.JsonIgnore;
import org.jspecify.annotations.NonNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;

/**
 * Configuration properties for Deepgram Speech-to-Text service.
 */
@ConfigurationProperties(prefix = "spring.deepgram")
@Validated
public record DeepgramProperties(
        @JsonIgnore @NotBlank String apiKey,
        @NotBlank String model,
        @NotBlank String language,
        @NotNull Boolean punctuate,
        @NotNull Duration timeout,
        @NotNull WebSocketConfig websocket
) {
    public DeepgramProperties {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalArgumentException("Deepgram API key must not be blank");
        }
        if (model == null || model.isBlank()) {
            throw new IllegalArgumentException("Deepgram model must not be blank");
        }
        if (language == null || language.isBlank()) {
            throw new IllegalArgumentException("Deepgram language must not be blank");
        }
        if (punctuate == null) {
            throw new IllegalArgumentException("Deepgram punctuate must not be null");
        }
        if (timeout == null || timeout.isNegative() || timeout.isZero()) {
            throw new IllegalArgumentException("Deepgram timeout must be positive");
        }
        if (websocket == null) {
            throw new IllegalArgumentException("Deepgram websocket config must not be null");
        }
    }

    /**
     * Builds the WebSocket URL for Deepgram API with configured query parameters.
     * Includes mulaw encoding support for Twilio audio format.
     *
     * @return Full WebSocket URL with query parameters
     */
    @Override
    public @NonNull String toString() {
        return "DeepgramProperties[" +
                "apiKey='" + (apiKey != null ? "***" : "null") + "'" +
                ", model='" + model + "'" +
                ", language='" + language + "'" +
                ", punctuate=" + punctuate +
                ", timeout=" + timeout +
                ", websocket=" + websocket +
                ']';
    }

    public String buildWebSocketUrl() {
        return String.format(
                "%s?model=%s&language=%s&punctuate=%s&encoding=mulaw&sample_rate=8000",
                websocket.endpoint(),
                model,
                language,
                punctuate
        );
    }

    public record WebSocketConfig(
            @NotBlank String endpoint,
            @NotNull Duration connectTimeout,
            @NotNull Integer maxReconnectAttempts,
            @NotNull Duration reconnectDelay
    ) {
        public WebSocketConfig {
            if (endpoint == null || endpoint.isBlank()) {
                throw new IllegalArgumentException("WebSocket endpoint must not be blank");
            }
            if (connectTimeout == null || connectTimeout.isNegative() || connectTimeout.isZero()) {
                throw new IllegalArgumentException("WebSocket connect timeout must be positive");
            }
            if (maxReconnectAttempts == null || maxReconnectAttempts < 0) {
                throw new IllegalArgumentException("Max reconnect attempts must not be negative");
            }
            if (reconnectDelay == null || reconnectDelay.isNegative()) {
                throw new IllegalArgumentException("Reconnect delay must not be negative");
            }
        }
    }
}
