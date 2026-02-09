package com.worksphere.secretary.knowledge.infrastructure.embedding.local;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Configuration properties for Ollama-based local embedding service.
 */
@Component
@ConfigurationProperties(prefix = "embedding.local")
public class LocalEmbeddingProperties {

    /**
     * Ollama API base URL.
     * Default: http://localhost:11434
     */
    private String apiUrl = "http://localhost:11434";

    /**
     * Model name to use for embeddings.
     * Supported models:
     * - mxbai-embed-large (1024 dims, MTEB: 64.7) - Recommended for English
     * - nomic-embed-text (768 dims, MTEB: 62.4) - Balanced performance
     * - multilingual-e5-base (768 dims, MTEB: ~64) - Multilingual support (100+ languages)
     * - all-minilm (384 dims) - Fast/small footprint
     */
    private String modelName = "mxbai-embed-large";

    /**
     * Embedding vector dimensions for the selected model.
     * Must match the model's actual output dimensions.
     */
    private int dimensions = 1024;

    /**
     * Request timeout in milliseconds.
     * Default: 30 seconds
     */
    private int timeoutMs = 30000;

    /**
     * Maximum batch size for batch embedding generation.
     * Default: 32 texts per batch
     */
    private int maxBatchSize = 32;

    public String getApiUrl() {
        return apiUrl;
    }

    public void setApiUrl(String apiUrl) {
        this.apiUrl = apiUrl;
    }

    public String getModelName() {
        return modelName;
    }

    public void setModelName(String modelName) {
        this.modelName = modelName;
    }

    public int getDimensions() {
        return dimensions;
    }

    public void setDimensions(int dimensions) {
        this.dimensions = dimensions;
    }

    public int getTimeoutMs() {
        return timeoutMs;
    }

    public void setTimeoutMs(int timeoutMs) {
        this.timeoutMs = timeoutMs;
    }

    public int getMaxBatchSize() {
        return maxBatchSize;
    }

    public void setMaxBatchSize(int maxBatchSize) {
        this.maxBatchSize = maxBatchSize;
    }
}
