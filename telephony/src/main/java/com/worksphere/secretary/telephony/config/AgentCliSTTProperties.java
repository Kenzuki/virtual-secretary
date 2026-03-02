package com.worksphere.secretary.telephony.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Configuration properties for agent-cli WebSocket streaming STT provider.
 * Active when voice.stt.provider=agent-cli.
 */
@ConfigurationProperties(prefix = "voice.stt.agent-cli")
@Validated
public record AgentCliSTTProperties(
        @NotBlank String baseUrl,
        String language,
        @NotNull Duration stopDrainTimeout,
        @NotNull Duration connectTimeout
) {
    /**
     * Returns the full WebSocket endpoint URL, normalising http→ws scheme.
     */
    public String buildWebSocketUrl() {
        String url = baseUrl.replaceFirst("^http", "ws") + "/v1/audio/transcriptions/stream";
        if (language != null && !language.isBlank()) {
            url += "?language=" + language;
        }
        return url;
    }
}
