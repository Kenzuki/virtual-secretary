package com.worksphere.secretary.config;

import com.worksphere.secretary.api.telephony.TwilioMediaStreamHandler;
import com.worksphere.secretary.infrastructure.config.ApiProperties;
import com.worksphere.secretary.infrastructure.security.TwilioWebSocketHandshakeInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.standard.ServletServerContainerFactoryBean;

/**
 * Configuration for WebSocket support.
 * Enables Twilio Media Streams integration via WebSocket.
 */
@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final TwilioMediaStreamHandler mediaStreamHandler;
    private final ApiProperties apiProperties;

    public WebSocketConfig(TwilioMediaStreamHandler mediaStreamHandler, ApiProperties apiProperties) {
        this.mediaStreamHandler = mediaStreamHandler;
        this.apiProperties = apiProperties;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(mediaStreamHandler, "/api/telephony/media-stream")
                .setAllowedOrigins(apiProperties.webSocket().allowedOrigins())
                .addInterceptors(twilioHandshakeInterceptor());
    }

    @Bean
    public TwilioWebSocketHandshakeInterceptor twilioHandshakeInterceptor() {
        return new TwilioWebSocketHandshakeInterceptor(apiProperties);
    }

    // Only for testing purposes, adjust buffer sizes for media stream handling (Twilio uses small chunks of data)
    @Bean
    public ServletServerContainerFactoryBean createWebSocketContainer() {
        ServletServerContainerFactoryBean container = new ServletServerContainerFactoryBean();
        container.setMaxTextMessageBufferSize(64 * 1024);  // 64 KB
        container.setMaxBinaryMessageBufferSize(64 * 1024);
        return container;
    }
}
