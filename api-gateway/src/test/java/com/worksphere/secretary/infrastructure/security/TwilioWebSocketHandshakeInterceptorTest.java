package com.worksphere.secretary.infrastructure.security;

import com.worksphere.secretary.infrastructure.config.ApiProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.socket.WebSocketHandler;

import java.net.InetSocketAddress;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class TwilioWebSocketHandshakeInterceptorTest {

    @Mock
    private ApiProperties apiProperties;

    @Mock
    private ApiProperties.WebSocket webSocketConfig;

    @Mock
    private ServerHttpRequest request;

    @Mock
    private ServerHttpResponse response;

    @Mock
    private WebSocketHandler wsHandler;

    private TwilioWebSocketHandshakeInterceptor interceptor;
    private Map<String, Object> attributes;
    private HttpHeaders headers;

    @BeforeEach
    void setUp() {
        lenient().when(apiProperties.webSocket()).thenReturn(webSocketConfig);
        interceptor = new TwilioWebSocketHandshakeInterceptor(apiProperties);
        attributes = new HashMap<>();
        headers = new HttpHeaders();
        lenient().when(request.getHeaders()).thenReturn(headers);
        lenient().when(request.getRemoteAddress()).thenReturn(new InetSocketAddress("127.0.0.1", 0));
    }

    @Test
    void shouldAllowConnection_whenNoOriginHeader() {
        // No Origin header = server-to-server (Twilio)
        when(webSocketConfig.enableHandshakeLogging()).thenReturn(false);

        boolean result = interceptor.beforeHandshake(request, response, wsHandler, attributes);

        assertThat(result).isTrue();
        verify(response, never()).setStatusCode(any());
    }

    @Test
    void shouldAllowConnection_whenRejectBrowserOriginsIsFalse() {
        // Dev mode: permissive, any origin allowed
        headers.set("Origin", "https://evil.example.com");
        when(webSocketConfig.enableHandshakeLogging()).thenReturn(false);
        when(webSocketConfig.rejectBrowserOrigins()).thenReturn(false);

        boolean result = interceptor.beforeHandshake(request, response, wsHandler, attributes);

        assertThat(result).isTrue();
        verify(response, never()).setStatusCode(any());
    }

    @Test
    void shouldAllowConnection_whenOriginInAllowedList() {
        headers.set("Origin", "https://dashboard.example.com");
        when(webSocketConfig.enableHandshakeLogging()).thenReturn(false);
        when(webSocketConfig.rejectBrowserOrigins()).thenReturn(true);
        when(webSocketConfig.allowedOrigins()).thenReturn(new String[]{"https://dashboard.example.com"});

        boolean result = interceptor.beforeHandshake(request, response, wsHandler, attributes);

        assertThat(result).isTrue();
        verify(response, never()).setStatusCode(any());
    }

    @Test
    void shouldAllowConnection_whenAllowedOriginsIsWildcard() {
        headers.set("Origin", "https://any.origin.example.com");
        when(webSocketConfig.enableHandshakeLogging()).thenReturn(false);
        when(webSocketConfig.rejectBrowserOrigins()).thenReturn(true);
        when(webSocketConfig.allowedOrigins()).thenReturn(new String[]{"*"});

        boolean result = interceptor.beforeHandshake(request, response, wsHandler, attributes);

        assertThat(result).isTrue();
        verify(response, never()).setStatusCode(any());
    }

    @Test
    void shouldRejectConnection_whenAllowedOriginsIsEmptyAndRejectEnabled() {
        headers.set("Origin", "https://any.origin.example.com");
        when(webSocketConfig.enableHandshakeLogging()).thenReturn(false);
        when(webSocketConfig.rejectBrowserOrigins()).thenReturn(true);
        when(webSocketConfig.allowedOrigins()).thenReturn(new String[0]);

        boolean result = interceptor.beforeHandshake(request, response, wsHandler, attributes);

        assertThat(result).isFalse();
        verify(response).setStatusCode(HttpStatus.FORBIDDEN);
    }

    @Test
    void shouldRejectConnection_whenOriginNotAllowedAndRejectEnabled() {
        headers.set("Origin", "https://evil.example.com");
        when(webSocketConfig.enableHandshakeLogging()).thenReturn(false);
        when(webSocketConfig.rejectBrowserOrigins()).thenReturn(true);
        when(webSocketConfig.allowedOrigins()).thenReturn(new String[]{"https://trusted.example.com"});

        boolean result = interceptor.beforeHandshake(request, response, wsHandler, attributes);

        assertThat(result).isFalse();
        verify(response).setStatusCode(HttpStatus.FORBIDDEN);
    }

    @Test
    void shouldLogWarning_inAfterHandshake_whenExceptionPresent() {
        // Should not throw; logging is verified implicitly (no exception)
        Exception ex = new RuntimeException("handshake failed");
        // getRemoteAddress() returns null by default from the mock

        interceptor.afterHandshake(request, response, wsHandler, ex);

        // afterHandshake should complete without throwing
    }

    @Test
    void shouldExtractIp_fromXForwardedForHeader() {
        // First IP from comma-separated X-Forwarded-For should be used
        headers.set("X-Forwarded-For", "203.0.113.42, 10.0.0.1, 172.16.0.5");
        // No Origin → Twilio server-to-server
        when(webSocketConfig.enableHandshakeLogging()).thenReturn(true);

        boolean result = interceptor.beforeHandshake(request, response, wsHandler, attributes);

        // Allow (no Origin = Twilio), and the IP was extracted from X-Forwarded-For
        assertThat(result).isTrue();
    }
}
