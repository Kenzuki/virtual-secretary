package com.worksphere.secretary.knowledge.infrastructure.openai;

import com.fasterxml.jackson.annotation.JsonIgnore;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Configuration properties for OpenAI API.
 */
@Component
@ConfigurationProperties(prefix = "openai")
public class OpenAIProperties {

    /**
     * OpenAI API key.
     * Should be set via environment variable or application properties.
     */
    private String apiKey;

    /**
     * Embedding model to use.
     * Default: text-embedding-3-small (1536 dimensions)
     * Alternative: text-embedding-3-large (3072 dimensions)
     */
    private String embeddingModel = "text-embedding-3-small";

    /**
     * Timeout for API calls in milliseconds.
     */
    private int timeoutMs = 30000;

    /**
     * Maximum embedding requests per minute per tenant.
     */
    private int rateLimitRequestsPerMinute = 60;

    /**
     * Time in minutes after which an idle tenant rate-limit bucket is evicted from memory.
     * Default: 10 minutes.
     */
    private int rateLimitBucketIdleExpiryMinutes = 10;

    /**
     * Number of consecutive failures before the circuit opens.
     */
    private int circuitBreakerFailureThreshold = 5;

    /**
     * Time in milliseconds before the circuit transitions from OPEN to HALF_OPEN.
     */
    private long circuitBreakerRecoveryTimeoutMs = 60_000;

    @JsonIgnore
    public String getApiKey() {
        return apiKey;
    }

    @Override
    public String toString() {
        return "OpenAIProperties[" +
                "apiKey='" + (apiKey != null ? "***" : "null") + "'" +
                ", embeddingModel='" + embeddingModel + "'" +
                ", timeoutMs=" + timeoutMs +
                ", rateLimitRequestsPerMinute=" + rateLimitRequestsPerMinute +
                ", rateLimitBucketIdleExpiryMinutes=" + rateLimitBucketIdleExpiryMinutes +
                ", circuitBreakerFailureThreshold=" + circuitBreakerFailureThreshold +
                ", circuitBreakerRecoveryTimeoutMs=" + circuitBreakerRecoveryTimeoutMs +
                ']';
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public String getEmbeddingModel() {
        return embeddingModel;
    }

    public void setEmbeddingModel(String embeddingModel) {
        this.embeddingModel = embeddingModel;
    }

    public int getTimeoutMs() {
        return timeoutMs;
    }

    public void setTimeoutMs(int timeoutMs) {
        this.timeoutMs = timeoutMs;
    }

    public int getRateLimitRequestsPerMinute() {
        return rateLimitRequestsPerMinute;
    }

    public void setRateLimitRequestsPerMinute(int rateLimitRequestsPerMinute) {
        this.rateLimitRequestsPerMinute = rateLimitRequestsPerMinute;
    }

    public int getRateLimitBucketIdleExpiryMinutes() {
        return rateLimitBucketIdleExpiryMinutes;
    }

    public void setRateLimitBucketIdleExpiryMinutes(int rateLimitBucketIdleExpiryMinutes) {
        this.rateLimitBucketIdleExpiryMinutes = rateLimitBucketIdleExpiryMinutes;
    }

    public int getCircuitBreakerFailureThreshold() {
        return circuitBreakerFailureThreshold;
    }

    public void setCircuitBreakerFailureThreshold(int circuitBreakerFailureThreshold) {
        this.circuitBreakerFailureThreshold = circuitBreakerFailureThreshold;
    }

    public long getCircuitBreakerRecoveryTimeoutMs() {
        return circuitBreakerRecoveryTimeoutMs;
    }

    public void setCircuitBreakerRecoveryTimeoutMs(long circuitBreakerRecoveryTimeoutMs) {
        this.circuitBreakerRecoveryTimeoutMs = circuitBreakerRecoveryTimeoutMs;
    }
}
