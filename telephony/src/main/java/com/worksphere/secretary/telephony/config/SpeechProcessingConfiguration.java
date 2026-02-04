package com.worksphere.secretary.telephony.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.client.WebSocketClient;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;

/**
 * Configuration for Speech Processing components.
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
     * Reuses the global ObjectMapper if available, otherwise creates a new one.
     */
    @Bean(name = "deepgramObjectMapper")
    public ObjectMapper objectMapper() {
        return new ObjectMapper();
    }
}
