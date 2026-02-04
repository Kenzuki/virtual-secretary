package com.worksphere.secretary.telephony.application;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

/**
 * Configuration properties for the voice processing pipeline.
 * <p>
 * Stage 8.3: Voice Pipeline Configuration
 */
@ConfigurationProperties(prefix = "voice-pipeline")
@Validated
public class VoicePipelineProperties {

    /**
     * Minimum STT confidence threshold (0.0 - 1.0).
     * Transcripts below this threshold trigger clarification.
     */
    @Min(0)
    @Max(1)
    private double minConfidenceThreshold = 0.6;

    /**
     * Maximum acceptable pipeline latency in milliseconds.
     * Latencies above this threshold trigger warnings.
     */
    @Min(100)
    private long maxLatencyWarningMs = 2000;

    /**
     * Message to send when STT confidence is too low.
     */
    @NotBlank
    private String lowConfidenceClarificationMessage =
            "Przepraszam, nie dosłyszałem. Czy możesz powtórzyć?";

    /**
     * Message to send when processing encounters an error.
     */
    @NotBlank
    private String processingErrorMessage =
            "Przepraszam, wystąpił problem z przetwarzaniem. Proszę poczekać, łączę z konsultantem.";

    /**
     * Enable detailed pipeline metrics logging.
     */
    private boolean enableMetricsLogging = true;

    /**
     * Enable graceful degradation on errors.
     * When true, errors trigger escalation instead of call termination.
     */
    private boolean enableGracefulDegradation = true;

    // Getters and setters

    public double getMinConfidenceThreshold() {
        return minConfidenceThreshold;
    }

    public void setMinConfidenceThreshold(double minConfidenceThreshold) {
        this.minConfidenceThreshold = minConfidenceThreshold;
    }

    public long getMaxLatencyWarningMs() {
        return maxLatencyWarningMs;
    }

    public void setMaxLatencyWarningMs(long maxLatencyWarningMs) {
        this.maxLatencyWarningMs = maxLatencyWarningMs;
    }

    public String getLowConfidenceClarificationMessage() {
        return lowConfidenceClarificationMessage;
    }

    public void setLowConfidenceClarificationMessage(String lowConfidenceClarificationMessage) {
        this.lowConfidenceClarificationMessage = lowConfidenceClarificationMessage;
    }

    public String getProcessingErrorMessage() {
        return processingErrorMessage;
    }

    public void setProcessingErrorMessage(String processingErrorMessage) {
        this.processingErrorMessage = processingErrorMessage;
    }

    public boolean isEnableMetricsLogging() {
        return enableMetricsLogging;
    }

    public void setEnableMetricsLogging(boolean enableMetricsLogging) {
        this.enableMetricsLogging = enableMetricsLogging;
    }

    public boolean isEnableGracefulDegradation() {
        return enableGracefulDegradation;
    }

    public void setEnableGracefulDegradation(boolean enableGracefulDegradation) {
        this.enableGracefulDegradation = enableGracefulDegradation;
    }
}
