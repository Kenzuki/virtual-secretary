package com.worksphere.secretary.infrastructure.security;

import com.worksphere.secretary.infrastructure.config.ApiProperties;
import com.worksphere.secretary.infrastructure.logging.LoggingContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Objects;

/**
 * Filter that validates API key from request header.
 * Sets authentication in SecurityContext if valid.
 */
public class ApiKeyAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(ApiKeyAuthenticationFilter.class);

    private final ApiKeyAuthenticationService authenticationService;
    private final ApiProperties apiProperties;

    public ApiKeyAuthenticationFilter(
            ApiKeyAuthenticationService authenticationService,
            ApiProperties apiProperties
    ) {
        this.authenticationService = authenticationService;
        this.apiProperties = apiProperties;
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {

        // Skip if already authenticated by CookieSessionAuthenticationFilter
        if (SecurityContextHolder.getContext().getAuthentication() != null) {
            filterChain.doFilter(request, response);
            return;
        }

        String apiKey = extractApiKey(request);

        if (apiKey != null) {
            try {
                Authentication authentication = authenticationService.authenticate(apiKey);
                SecurityContextHolder.getContext().setAuthentication(authentication);

                // Add tenant to logging context if present
                if (authentication.getPrincipal() instanceof ApiKeyPrincipal principal) {
                    LoggingContext.setTenantId(principal.tenantId());
                }

                log.debug("API key authentication successful for tenant: {}",
                        ((ApiKeyPrincipal) Objects.requireNonNull(authentication.getPrincipal())).tenantId());

            } catch (BadCredentialsException e) {
                log.warn("Invalid API key provided");
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.getWriter().write("{\"error\":\"Invalid API key\"}");
                return;
            }
        }

        filterChain.doFilter(request, response);
    }

    private String extractApiKey(HttpServletRequest request) {
        String header = apiProperties.security().apiKeyHeader();
        return request.getHeader(header);
    }
}
