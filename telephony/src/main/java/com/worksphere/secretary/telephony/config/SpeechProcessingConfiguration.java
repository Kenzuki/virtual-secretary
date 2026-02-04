package com.worksphere.secretary.telephony.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.worksphere.secretary.telephony.application.AudioBufferManager;
import com.worksphere.secretary.telephony.application.SpeechSynthesisService;
import com.worksphere.secretary.telephony.domain.service.TextToSpeechService;
import com.worksphere.secretary.telephony.infrastructure.elevenlabs.*;
import com.worksphere.secretary.tenant.application.TenantService;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.socket.client.WebSocketClient;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;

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
     */
    @Bean
    public RestTemplate elevenLabsRestTemplate() {
        return new RestTemplate();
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
