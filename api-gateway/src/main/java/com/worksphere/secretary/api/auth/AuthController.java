package com.worksphere.secretary.api.auth;

import com.worksphere.secretary.infrastructure.security.ApiKeyAuthenticationService;
import com.worksphere.secretary.infrastructure.security.ApiKeyPrincipal;
import com.worksphere.secretary.infrastructure.security.CookieHelper;
import com.worksphere.secretary.infrastructure.security.SessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.Objects;

/**
 * Handles session-based authentication for the admin panel.
 * All endpoints are publicly accessible (no API key required).
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    private final ApiKeyAuthenticationService authenticationService;
    private final SessionService sessionService;
    private final CookieHelper cookieHelper;

    public AuthController(
            ApiKeyAuthenticationService authenticationService,
            SessionService sessionService,
            CookieHelper cookieHelper
    ) {
        this.authenticationService = authenticationService;
        this.sessionService = sessionService;
        this.cookieHelper = cookieHelper;
    }

    /**
     * Validates the API key, creates a Redis session, and sets an httpOnly cookie.
     */
    @PostMapping("/login")
    public ResponseEntity<AuthStatusResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletResponse response
    ) {
        try {
            var authentication = authenticationService.authenticate(request.apiKey());
            ApiKeyPrincipal principal = (ApiKeyPrincipal) authentication.getPrincipal();

            Objects.requireNonNull(principal);
            String sessionId = sessionService.createSession(principal.tenantId(), principal.tenantName());
            cookieHelper.addSessionCookie(response, sessionId);

            log.info("Login successful for tenant: {}", principal.tenantId());
            return ResponseEntity.ok(new AuthStatusResponse(true, principal.tenantId(), principal.tenantName()));

        } catch (BadCredentialsException e) {
            log.warn("Login failed: {}", e.getMessage());
            return ResponseEntity.status(401).body(AuthStatusResponse.unauthenticated());
        }
    }

    /**
     * Deletes the session from Redis and clears the cookie.
     */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        cookieHelper.extractSessionId(request).ifPresent(sessionId -> {
            sessionService.deleteSession(sessionId);
            log.debug("Logged out session {}", sessionId);
        });
        cookieHelper.clearSessionCookie(response);
        return ResponseEntity.noContent().build();
    }

    /**
     * Returns authentication status based on current SecurityContext.
     * Always returns 200 — frontend checks the `authenticated` field.
     */
    @GetMapping("/status")
    public ResponseEntity<AuthStatusResponse> status() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getPrincipal() instanceof ApiKeyPrincipal principal) {
            return ResponseEntity.ok(new AuthStatusResponse(true, principal.tenantId(), principal.tenantName()));
        }
        return ResponseEntity.ok(AuthStatusResponse.unauthenticated());
    }
}
