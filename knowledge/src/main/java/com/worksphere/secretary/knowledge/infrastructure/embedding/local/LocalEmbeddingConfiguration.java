package com.worksphere.secretary.knowledge.infrastructure.embedding.local;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

/**
 * Spring configuration for local embedding services.
 * Active when embedding.provider=LOCAL.
 */
@Configuration
@ConditionalOnProperty(name = "embedding.provider", havingValue = "LOCAL")
public class LocalEmbeddingConfiguration {

    /**
     * RestTemplate configured for Ollama API calls.
     * Uses timeouts from LocalEmbeddingProperties.
     */
    @Bean
    public RestTemplate ollamaRestTemplate(LocalEmbeddingProperties properties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000); // 5s connection timeout
        factory.setReadTimeout(properties.getTimeoutMs());

        return new RestTemplate(factory);
    }
}
