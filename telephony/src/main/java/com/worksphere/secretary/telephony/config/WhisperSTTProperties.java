package com.worksphere.secretary.telephony.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Configuration properties for Whisper STT (Speaches / faster-whisper-server).
 */
@ConfigurationProperties(prefix = "voice.stt.whisper")
@Validated
public record WhisperSTTProperties(
        @NotBlank String baseUrl,
        @NotBlank String model,
        @NotBlank String language,
        @NotNull Duration requestTimeout,
        @NotNull SilenceDetectionConfig silenceDetection
) {
    public record SilenceDetectionConfig(
            @NotNull Integer silenceThresholdMs,
            @NotNull Integer minUtteranceDurationMs,
            @NotNull Integer maxBufferDurationMs,
            @NotNull Integer silenceAmplitudeThreshold
    ) {}
}
