package com.worksphere.secretary.infrastructure.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Configuration properties for AI service integrations.
 * Bound from application.yml with prefix "ai".
 */
@ConfigurationProperties(prefix = "ai")
@Validated
public record AiServiceProperties(
        Claude claude,
        Deepgram deepgram,
        ElevenLabs elevenLabs
) {

    public record Claude(
            @NotBlank String apiKey,
            @NotBlank String model,
            @Positive double temperature,
            @Positive int maxTokens,
            Duration timeout
    ) {
        public Claude {
            if (model == null || model.isBlank()) {
                model = "claude-3-5-sonnet-20241022";
            }
            if (temperature <= 0) {
                temperature = 0.7;
            }
            if (timeout == null) {
                timeout = Duration.ofSeconds(30);
            }
        }
    }

    public record Deepgram(
            @NotBlank String apiKey,
            String model,
            String language,
            boolean punctuate,
            Duration timeout
    ) {
        public Deepgram {
            if (model == null || model.isBlank()) {
                model = "nova-2";
            }
            if (language == null || language.isBlank()) {
                language = "pl";
            }
            if (timeout == null) {
                timeout = Duration.ofSeconds(10);
            }
        }
    }

    public record ElevenLabs(
            @NotBlank String apiKey,
            String defaultVoiceId,
            String model,
            double stability,
            double similarityBoost,
            Duration timeout
    ) {
        public ElevenLabs {
            if (model == null || model.isBlank()) {
                model = "eleven_multilingual_v2";
            }
            if (stability <= 0) {
                stability = 0.5;
            }
            if (similarityBoost <= 0) {
                similarityBoost = 0.75;
            }
            if (timeout == null) {
                timeout = Duration.ofSeconds(15);
            }
        }
    }
}
