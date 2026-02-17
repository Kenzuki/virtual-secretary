package com.worksphere.secretary.telephony.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Configuration properties for Piper TTS (local Docker-based TTS).
 */
@ConfigurationProperties(prefix = "spring.piper-tts")
@Validated
public record PiperTTSProperties(
        @NotBlank String baseUrl,
        @NotBlank String defaultVoiceId,
        @NotNull Duration requestTimeout
) implements TTSProviderProperties {
}
