package com.worksphere.secretary.infrastructure.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Filter that authenticates requests via httpOnly session cookie.
 * Runs before ApiKeyAuthenticationFilter. If the session is valid,
 * the SecurityContext is populated and API key header auth is skipped.
 * If Redis is unavailable, logs a warning and falls through to API key auth.
 */
public class CookieSessionAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(CookieSessionAuthenticationFilter.class);

    private final SessionService sessionService;
    private final CookieHelper cookieHelper;

    public CookieSessionAuthenticationFilter(SessionService sessionService, CookieHelper cookieHelper) {
        this.sessionService = sessionService;
        this.cookieHelper = cookieHelper;
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {

        // Skip if already authenticated (e.g. by a previous filter)
        if (SecurityContextHolder.getContext().getAuthentication() != null) {
            filterChain.doFilter(request, response);
            return;
        }

        cookieHelper.extractSessionId(request).ifPresent(sessionId -> {
            try {
                sessionService.findSession(sessionId).ifPresent(sessionData -> {
                    ApiKeyPrincipal principal = new ApiKeyPrincipal(
                            null,
                            sessionData.tenantId(),
                            sessionData.tenantName()
                    );
                    UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                            principal,
                            null,
                            List.of(new SimpleGrantedAuthority("ROLE_TENANT"))
                    );
                    SecurityContextHolder.getContext().setAuthentication(auth);
                    log.debug("Session auth successful for tenant: {}", sessionData.tenantId());
                });
            } catch (Exception e) {
                log.warn("Redis unavailable or session lookup failed, falling through to API key auth: {}", e.getMessage());
            }
        });

        filterChain.doFilter(request, response);
    }
}
