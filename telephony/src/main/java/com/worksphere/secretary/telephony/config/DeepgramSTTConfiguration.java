package com.worksphere.secretary.telephony.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.worksphere.secretary.telephony.domain.service.SpeechToTextService;
import com.worksphere.secretary.telephony.infrastructure.deepgram.DeepgramSpeechToTextService;
import com.worksphere.secretary.telephony.infrastructure.deepgram.DeepgramWebSocketClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.client.WebSocketClient;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;

/**
 * Configuration for Deepgram STT provider (cloud WebSocket streaming).
 * Active when voice.stt.provider=deepgram (default).
 */
@Configuration
@ConditionalOnProperty(name = "voice.stt.provider", havingValue = "deepgram", matchIfMissing = true)
@EnableConfigurationProperties(DeepgramProperties.class)
public class DeepgramSTTConfiguration {

    @Bean
    public WebSocketClient webSocketClient() {
        return new StandardWebSocketClient();
    }

    @Bean(name = "deepgramObjectMapper")
    public ObjectMapper deepgramObjectMapper() {
        return new ObjectMapper();
    }

    @Bean
    public DeepgramWebSocketClient deepgramWebSocketClient(
            WebSocketClient webSocketClient,
            DeepgramProperties properties,
            ObjectMapper deepgramObjectMapper
    ) {
        return new DeepgramWebSocketClient(webSocketClient, properties, deepgramObjectMapper);
    }

    @Bean
    public SpeechToTextService speechToTextService(DeepgramWebSocketClient deepgramWebSocketClient) {
        return new DeepgramSpeechToTextService(deepgramWebSocketClient);
    }
}
