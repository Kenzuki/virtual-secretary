package com.worksphere.secretary.knowledge.infrastructure.openai;

import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.core5.http.io.SocketConfig;
import org.apache.hc.core5.util.TimeValue;
import org.apache.hc.core5.util.Timeout;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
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
        var connectionManager = PoolingHttpClientConnectionManagerBuilder.create()
                .setMaxConnTotal(20)
                .setMaxConnPerRoute(10)
                .setDefaultConnectionConfig(
                        ConnectionConfig.custom()
                                .setConnectTimeout(Timeout.ofMilliseconds(properties.getTimeoutMs()))
                                .setSocketTimeout(Timeout.ofMilliseconds(properties.getTimeoutMs()))
                                .build())
                .setDefaultSocketConfig(
                        SocketConfig.custom()
                                .setSoTimeout(Timeout.ofMilliseconds(properties.getTimeoutMs()))
                                .build())
                .build();

        CloseableHttpClient httpClient = HttpClients.custom()
                .setConnectionManager(connectionManager)
                .evictIdleConnections(TimeValue.ofSeconds(30))
                .build();

        return new RestTemplate(new HttpComponentsClientHttpRequestFactory(httpClient));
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
