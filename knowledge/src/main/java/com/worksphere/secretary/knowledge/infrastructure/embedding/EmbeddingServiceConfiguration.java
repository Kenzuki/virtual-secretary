package com.worksphere.secretary.knowledge.infrastructure.embedding;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Root configuration for embedding services.
 * Logs active provider on startup.
 */
@Configuration
@EnableConfigurationProperties({
        EmbeddingProperties.class
})
public class EmbeddingServiceConfiguration {

    private static final Logger log = LoggerFactory.getLogger(EmbeddingServiceConfiguration.class);

    private final EmbeddingProperties embeddingProperties;

    public EmbeddingServiceConfiguration(EmbeddingProperties embeddingProperties) {
        this.embeddingProperties = embeddingProperties;
    }

    @PostConstruct
    public void logActiveProvider() {
        log.info("Embedding provider configured: {}", embeddingProperties.getProvider());
        if (embeddingProperties.getDimensions() != null) {
            log.info("Embedding dimensions override: {}", embeddingProperties.getDimensions());
        }
    }
}
