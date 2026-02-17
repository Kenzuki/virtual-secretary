package com.worksphere.secretary.telephony.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.client.WebSocketClient;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;

/**
 * Configuration for shared Speech Processing components (STT).
 * TTS-specific beans are in ElevenLabsTTSConfiguration / PiperTTSConfiguration.
 */
@Configuration
@EnableConfigurationProperties(DeepgramProperties.class)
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
     */
    @Bean(name = "deepgramObjectMapper")
    public ObjectMapper objectMapper() {
        return new ObjectMapper();
    }
}
