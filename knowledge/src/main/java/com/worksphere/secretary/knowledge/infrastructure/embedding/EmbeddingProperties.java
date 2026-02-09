package com.worksphere.secretary.knowledge.infrastructure.embedding;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Unified configuration for embedding provider selection.
 * Allows switching between OpenAI and local embedding services via configuration.
 */
@Component
@ConfigurationProperties(prefix = "embedding")
public class EmbeddingProperties {

    /**
     * Embedding provider type.
     */
    public enum Provider {
        OPENAI,
        LOCAL
    }

    /**
     * Active embedding provider (OPENAI or LOCAL).
     * Default: OPENAI (maintains backward compatibility).
     */
    private Provider provider = Provider.OPENAI;

    /**
     * Optional dimension override (if not specified, uses provider's default).
     * OpenAI: 1536 (text-embedding-3-small) or 3072 (text-embedding-3-large)
     * Local: depends on model (384, 768, 1024)
     */
    private Integer dimensions;

    public Provider getProvider() {
        return provider;
    }

    public void setProvider(Provider provider) {
        this.provider = provider;
    }

    public Integer getDimensions() {
        return dimensions;
    }

    public void setDimensions(Integer dimensions) {
        this.dimensions = dimensions;
    }
}
