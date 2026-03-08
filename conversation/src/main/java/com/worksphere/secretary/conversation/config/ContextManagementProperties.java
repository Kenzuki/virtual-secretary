package com.worksphere.secretary.conversation.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Configuration properties for Claude context management.
 * Controls token limits, truncation behavior, and usage tracking.
 */
@Component
@ConfigurationProperties(prefix = "ai.claude.context")
public class ContextManagementProperties {

    /**
     * Maximum input tokens allowed (context window - output buffer).
     * Default: 191,808 (200k - 8k output buffer).
     */
    private int maxInputTokens = 191_808;

    /**
     * Safety margin as a percentage of max tokens to use (0.0 - 1.0).
     * Default: 0.8 (use 80% of available tokens).
     */
    private double safetyMargin = 0.8;

    /**
     * Whether to enable automatic context truncation.
     * Default: true.
     */
    private boolean enableTruncation = true;

    /**
     * Whether to enable token usage tracking to database.
     * Default: true.
     */
    private boolean enableTracking = true;

    /**
     * Claude model name used for token usage tracking.
     * Default: claude-3-5-sonnet-20241022.
     */
    private String model = "claude-3-5-sonnet-20241022";

    public int getMaxInputTokens() {
        return maxInputTokens;
    }

    public void setMaxInputTokens(int maxInputTokens) {
        if (maxInputTokens <= 0) {
            throw new IllegalArgumentException("maxInputTokens must be positive");
        }
        this.maxInputTokens = maxInputTokens;
    }

    public double getSafetyMargin() {
        return safetyMargin;
    }

    public void setSafetyMargin(double safetyMargin) {
        if (safetyMargin < 0.0 || safetyMargin > 1.0) {
            throw new IllegalArgumentException("safetyMargin must be between 0.0 and 1.0");
        }
        this.safetyMargin = safetyMargin;
    }

    public boolean isEnableTruncation() {
        return enableTruncation;
    }

    public void setEnableTruncation(boolean enableTruncation) {
        this.enableTruncation = enableTruncation;
    }

    public boolean isEnableTracking() {
        return enableTracking;
    }

    public void setEnableTracking(boolean enableTracking) {
        this.enableTracking = enableTracking;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    /**
     * Calculates the target token count based on max tokens and safety margin.
     * This is the actual limit used before truncation kicks in.
     *
     * @return Target token count
     */
    public int getTargetTokenCount() {
        return (int) (maxInputTokens * safetyMargin);
    }
}
