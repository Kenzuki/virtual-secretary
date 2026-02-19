package com.worksphere.secretary.knowledge.infrastructure.openai;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

/**
 * Spring configuration for OpenAI integration.
 * <p>
 * Configures RestTemplate with appropriate timeouts for OpenAI API calls.
 */
@Configuration
public class OpenAIConfiguration {

    /**
     * Creates a RestTemplate configured for OpenAI API calls.
     * <p>
     * Sets connect and read timeouts based on OpenAIProperties configuration.
     *
     * @param properties OpenAI configuration properties
     * @return configured RestTemplate
     */
    @Bean
    public RestTemplate openAIRestTemplate(OpenAIProperties properties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(properties.getTimeoutMs());
        factory.setReadTimeout(properties.getTimeoutMs());

        RestTemplate restTemplate = new RestTemplate();
        restTemplate.setRequestFactory(factory);
        return restTemplate;
    }

    @Bean
    @ConditionalOnProperty(name = "embedding.provider", havingValue = "OPENAI", matchIfMissing = true)
    public OpenAICircuitBreaker openAICircuitBreaker(OpenAIProperties properties) {
        return new OpenAICircuitBreaker(
                properties.getCircuitBreakerFailureThreshold(),
                properties.getCircuitBreakerRecoveryTimeoutMs()
        );
    }
}
