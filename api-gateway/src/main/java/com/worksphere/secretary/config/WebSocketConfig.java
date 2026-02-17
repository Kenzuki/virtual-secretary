package com.worksphere.secretary.config;

import com.worksphere.secretary.api.telephony.TwilioMediaStreamHandler;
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

    public WebSocketConfig(TwilioMediaStreamHandler mediaStreamHandler) {
        this.mediaStreamHandler = mediaStreamHandler;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(mediaStreamHandler, "/api/telephony/media-stream")
                .setAllowedOrigins("*");  // TODO: Restrict to Twilio IPs in production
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
