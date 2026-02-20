package com.worksphere.secretary.infrastructure.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Optional;

/**
 * Helper for building httpOnly session cookies.
 * Uses response.addHeader() directly to support SameSite attribute,
 * which is not available through the standard Cookie API.
 */
@Component
public class CookieHelper {

    private final SessionProperties sessionProperties;

    public CookieHelper(SessionProperties sessionProperties) {
        this.sessionProperties = sessionProperties;
    }

    /**
     * Sets the session cookie on the response with full security attributes.
     */
    public void addSessionCookie(HttpServletResponse response, String sessionId) {
        long maxAgeSeconds = sessionProperties.ttl().toSeconds();
        StringBuilder cookie = new StringBuilder();
        cookie.append(sessionProperties.cookieName()).append("=").append(sessionId);
        cookie.append("; Path=").append(sessionProperties.cookiePath());
        cookie.append("; Max-Age=").append(maxAgeSeconds);
        cookie.append("; HttpOnly");
        if (sessionProperties.secureCookie()) {
            cookie.append("; Secure");
        }
        cookie.append("; SameSite=").append(sessionProperties.sameSite());

        response.addHeader("Set-Cookie", cookie.toString());
    }

    /**
     * Clears the session cookie by setting Max-Age=0.
     */
    public void clearSessionCookie(HttpServletResponse response) {
        StringBuilder cookie = new StringBuilder();
        cookie.append(sessionProperties.cookieName()).append("=");
        cookie.append("; Path=").append(sessionProperties.cookiePath());
        cookie.append("; Max-Age=0");
        cookie.append("; HttpOnly");
        if (sessionProperties.secureCookie()) {
            cookie.append("; Secure");
        }
        cookie.append("; SameSite=").append(sessionProperties.sameSite());

        response.addHeader("Set-Cookie", cookie.toString());
    }

    /**
     * Extracts the session ID from the request cookies.
     */
    public Optional<String> extractSessionId(HttpServletRequest request) {
        if (request.getCookies() == null) {
            return Optional.empty();
        }
        return Arrays.stream(request.getCookies())
                .filter(c -> sessionProperties.cookieName().equals(c.getName()))
                .map(Cookie::getValue)
                .filter(v -> !v.isBlank())
                .findFirst();
    }
}
