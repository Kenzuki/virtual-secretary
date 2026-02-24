package com.worksphere.secretary.telephony.config;

import com.fasterxml.jackson.annotation.JsonIgnore;
import org.jspecify.annotations.NonNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;

/**
 * Configuration properties for ElevenLabs Text-to-Speech service.
 */
@ConfigurationProperties(prefix = "spring.eleven-labs")
@Validated
public record ElevenLabsProperties(
        @JsonIgnore @NotBlank String apiKey,
        @NotBlank String model,
        @NotBlank String defaultVoiceId,
        @NotNull VoiceSettings voiceSettings,
        @NotNull WebSocketConfig websocket,
        @NotNull CacheConfig cache
) implements TTSProviderProperties {
    public ElevenLabsProperties {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalArgumentException("ElevenLabs API key must not be blank");
        }
        if (model == null || model.isBlank()) {
            throw new IllegalArgumentException("ElevenLabs model must not be blank");
        }
        if (defaultVoiceId == null || defaultVoiceId.isBlank()) {
            throw new IllegalArgumentException("ElevenLabs default voice ID must not be blank");
        }
        if (voiceSettings == null) {
            throw new IllegalArgumentException("ElevenLabs voice settings must not be null");
        }
        if (websocket == null) {
            throw new IllegalArgumentException("ElevenLabs websocket config must not be null");
        }
        if (cache == null) {
            throw new IllegalArgumentException("ElevenLabs cache config must not be null");
        }
    }

    @Override
    public @NonNull String toString() {
        return "ElevenLabsProperties[" +
                "apiKey='" + (apiKey != null ? "***" : "null") + "'" +
                ", model='" + model + "'" +
                ", defaultVoiceId='" + defaultVoiceId + "'" +
                ", voiceSettings=" + voiceSettings +
                ", websocket=" + websocket +
                ", cache=" + cache +
                ']';
    }

    /**
     * Builds the WebSocket URL for ElevenLabs API with the specified voice ID.
     * Includes output format configuration for Twilio compatibility (mulaw 8kHz).
     *
     * @param voiceId The voice ID to use for synthesis
     * @return Full WebSocket URL with voice ID and output format
     */
    public String buildWebSocketUrl(String voiceId) {
        return String.format(
                "%s/%s/stream-input?model_id=%s&output_format=ulaw_8000",
                websocket.endpoint(),
                voiceId,
                model
        );
    }

    public record VoiceSettings(
            @NotNull Double stability,
            @NotNull Double similarityBoost
    ) {
        public VoiceSettings {
            if (stability == null || stability < 0.0 || stability > 1.0) {
                throw new IllegalArgumentException("Voice stability must be between 0.0 and 1.0");
            }
            if (similarityBoost == null || similarityBoost < 0.0 || similarityBoost > 1.0) {
                throw new IllegalArgumentException("Voice similarity boost must be between 0.0 and 1.0");
            }
        }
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

    public record CacheConfig(
            @NotNull Duration ttl,
            @NotBlank String keyPrefix
    ) {
        public CacheConfig {
            if (ttl == null || ttl.isNegative() || ttl.isZero()) {
                throw new IllegalArgumentException("Cache TTL must be positive");
            }
            if (keyPrefix == null || keyPrefix.isBlank()) {
                throw new IllegalArgumentException("Cache key prefix must not be blank");
            }
        }
    }
}
