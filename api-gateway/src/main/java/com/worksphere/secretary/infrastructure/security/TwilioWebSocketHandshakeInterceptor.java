package com.worksphere.secretary.infrastructure.security;

import com.worksphere.secretary.infrastructure.config.ApiProperties;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Arrays;
import java.util.Map;

/**
 * WebSocket handshake interceptor for the Twilio Media Streams endpoint.
 *
 * <p>Security model:
 * <ul>
 *   <li>No {@code Origin} header → server-to-server connection (Twilio) → always allowed</li>
 *   <li>{@code Origin} present + {@code rejectBrowserOrigins=false} → dev/permissive mode → allowed</li>
 *   <li>{@code Origin} present + {@code rejectBrowserOrigins=true} + origin in allowlist → allowed</li>
 *   <li>{@code Origin} present + {@code rejectBrowserOrigins=true} + origin NOT in allowlist → 403 Forbidden</li>
 * </ul>
 *
 * <p>This prevents Cross-Site WebSocket Hijacking (CSWSH) from browser-initiated connections
 * while transparently allowing Twilio's server-to-server media stream connections.
 */
public class TwilioWebSocketHandshakeInterceptor implements HandshakeInterceptor {

    private static final Logger log = LoggerFactory.getLogger(TwilioWebSocketHandshakeInterceptor.class);

    private final ApiProperties apiProperties;

    public TwilioWebSocketHandshakeInterceptor(ApiProperties apiProperties) {
        this.apiProperties = apiProperties;
    }

    @Override
    public boolean beforeHandshake(@NonNull ServerHttpRequest request,
                                   @NonNull ServerHttpResponse response,
                                   @NonNull WebSocketHandler wsHandler,
                                   @NonNull Map<String, Object> attributes) {
        String clientIp = resolveClientIp(request);
        String origin = request.getHeaders().getFirst("Origin");

        if (apiProperties.webSocket().enableHandshakeLogging()) {
            log.info("WS handshake attempt: ip={}, origin={}", clientIp, origin);
        }

        // No Origin header = server-to-server (Twilio) - always allow
        if (origin == null) {
            return true;
        }

        // Browser connection: check rejectBrowserOrigins flag
        if (!apiProperties.webSocket().rejectBrowserOrigins()) {
            return true;  // permissive (dev mode)
        }

        // Check if origin is in allowlist
        if (isOriginAllowed(origin)) {
            return true;
        }

        log.warn("WS handshake rejected: browser origin not allowed. ip={}, origin={}", clientIp, origin);
        response.setStatusCode(HttpStatus.FORBIDDEN);
        return false;
    }

    @Override
    public void afterHandshake(@NonNull ServerHttpRequest request,
                               @NonNull ServerHttpResponse response,
                               @NonNull WebSocketHandler wsHandler,
                               Exception exception) {
        if (exception != null) {
            log.warn("WS handshake failed: ip={}, error={}", resolveClientIp(request), exception.getMessage());
        } else if (apiProperties.webSocket().enableHandshakeLogging()) {
            log.info("WS handshake completed: ip={}", resolveClientIp(request));
        }
    }

    private String resolveClientIp(ServerHttpRequest request) {
        String forwarded = request.getHeaders().getFirst("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].strip();
        }
        if (request instanceof ServletServerHttpRequest s) {
            return s.getServletRequest().getRemoteAddr();
        }

        return request.getRemoteAddress().getAddress().getHostAddress();
    }

    private boolean isOriginAllowed(String origin) {
        return Arrays.asList(apiProperties.webSocket().allowedOrigins()).contains("*")
                || Arrays.asList(apiProperties.webSocket().allowedOrigins()).contains(origin);
    }
}
