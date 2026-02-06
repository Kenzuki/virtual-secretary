package com.worksphere.secretary.telephony.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.worksphere.secretary.telephony.application.AudioBufferManager;
import com.worksphere.secretary.telephony.application.SpeechSynthesisService;
import com.worksphere.secretary.telephony.domain.service.TextToSpeechService;
import com.worksphere.secretary.telephony.infrastructure.elevenlabs.*;
import com.worksphere.secretary.tenant.application.TenantService;
import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManager;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.core5.http.io.SocketConfig;
import org.apache.hc.core5.util.TimeValue;
import org.apache.hc.core5.util.Timeout;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.socket.client.WebSocketClient;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;

import java.util.concurrent.TimeUnit;

/**
 * Configuration for Speech Processing components (STT and TTS).
 */
@Configuration
@EnableConfigurationProperties({DeepgramProperties.class, ElevenLabsProperties.class})
public class SpeechProcessingConfiguration {

    /**
     * WebSocket client for Deepgram streaming connections.
     */
    @Bean
    public WebSocketClient webSocketClient() {
        return new StandardWebSocketClient();
    }

    /**
     * ObjectMapper for JSON serialization/deserialization.
     * Reuses the global ObjectMapper if available, otherwise creates a new one.
     */
    @Bean(name = "deepgramObjectMapper")
    public ObjectMapper objectMapper() {
        return new ObjectMapper();
    }

    /**
     * RestTemplate for ElevenLabs REST API fallback.
     * Configured with connection pooling for optimal performance.
     */
    @Bean
    public RestTemplate elevenLabsRestTemplate() {
        PoolingHttpClientConnectionManager connectionManager =
                PoolingHttpClientConnectionManagerBuilder.create()
                        .setMaxConnTotal(100)              // Max total connections
                        .setMaxConnPerRoute(20)            // Max per route (ElevenLabs endpoint)
                        .setDefaultConnectionConfig(
                                ConnectionConfig.custom()
                                        .setConnectTimeout(Timeout.of(5, TimeUnit.SECONDS))
                                        .setSocketTimeout(Timeout.of(10, TimeUnit.SECONDS))
                                        .build())
                        .setDefaultSocketConfig(
                                SocketConfig.custom()
                                        .setSoTimeout(Timeout.of(10, TimeUnit.SECONDS))
                                        .build())
                        .build();

        CloseableHttpClient httpClient = HttpClients.custom()
                .setConnectionManager(connectionManager)
                .evictIdleConnections(TimeValue.ofSeconds(30)) // Cleanup idle connections
                .build();

        HttpComponentsClientHttpRequestFactory factory =
                new HttpComponentsClientHttpRequestFactory(httpClient);

        return new RestTemplate(factory);
    }

    /**
     * ElevenLabs WebSocket client for TTS streaming.
     */
    @Bean
    public ElevenLabsWebSocketClient elevenLabsWebSocketClient(
            WebSocketClient webSocketClient,
            ElevenLabsProperties properties,
            ObjectMapper objectMapper
    ) {
        return new ElevenLabsWebSocketClient(webSocketClient, properties, objectMapper);
    }

    /**
     * ElevenLabs cache for TTS audio caching.
     */
    @Bean
    public ElevenLabsCache elevenLabsCache(
            RedisTemplate<String, String> redisTemplate,
            ObjectMapper objectMapper,
            ElevenLabsProperties properties
    ) {
        return new ElevenLabsCache(redisTemplate, objectMapper, properties);
    }

    /**
     * Circuit breaker for ElevenLabs API operations.
     */
    @Bean
    public ElevenLabsCircuitBreaker elevenLabsCircuitBreaker() {
        return new ElevenLabsCircuitBreaker();
    }

    /**
     * ElevenLabs REST client for fallback TTS.
     */
    @Bean
    public ElevenLabsRestClient elevenLabsRestClient(
            RestTemplate elevenLabsRestTemplate,
            ElevenLabsProperties properties,
            ObjectMapper objectMapper
    ) {
        return new ElevenLabsRestClient(elevenLabsRestTemplate, properties, objectMapper);
    }

    /**
     * ElevenLabs TTS service implementation.
     */
    @Bean
    public TextToSpeechService textToSpeechService(
            ElevenLabsWebSocketClient webSocketClient,
            AudioBufferManager audioBufferManager,
            ElevenLabsProperties properties,
            ElevenLabsCache cache,
            ElevenLabsCircuitBreaker circuitBreaker,
            ElevenLabsRestClient restClient
    ) {
        return new ElevenLabsTextToSpeechService(
                webSocketClient,
                audioBufferManager,
                properties,
                cache,
                circuitBreaker,
                restClient
        );
    }

    /**
     * Speech synthesis orchestration service.
     */
    @Bean
    public SpeechSynthesisService speechSynthesisService(
            TextToSpeechService textToSpeechService,
            TenantService tenantService,
            ElevenLabsProperties properties
    ) {
        return new SpeechSynthesisService(textToSpeechService, tenantService, properties);
    }
}
