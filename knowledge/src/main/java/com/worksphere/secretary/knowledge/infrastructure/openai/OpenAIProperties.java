package com.worksphere.secretary.knowledge.infrastructure.openai;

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

    public String getApiKey() {
        return apiKey;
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
}
