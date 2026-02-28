package com.worksphere.secretary.infrastructure.security;

import com.worksphere.secretary.infrastructure.config.ApiProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfigurationSource;

/**
 * Security configuration for the application.
 * Configures cookie session auth (admin panel) and API key auth (machine-to-machine).
 * Filter order: CookieSessionAuthenticationFilter → ApiKeyAuthenticationFilter → TenantContextFilter → RateLimitingFilter
 */
@Configuration
@EnableWebSecurity
public class SecurityConfiguration {

    private final ApiKeyAuthenticationService authenticationService;
    private final ApiProperties apiProperties;
    private final CorsConfigurationSource corsConfigurationSource;
    private final RateLimitService rateLimitService;
    private final SessionService sessionService;
    private final CookieHelper cookieHelper;

    public SecurityConfiguration(
            ApiKeyAuthenticationService authenticationService,
            ApiProperties apiProperties,
            CorsConfigurationSource corsConfigurationSource,
            RateLimitService rateLimitService,
            SessionService sessionService,
            CookieHelper cookieHelper
    ) {
        this.authenticationService = authenticationService;
        this.apiProperties = apiProperties;
        this.corsConfigurationSource = corsConfigurationSource;
        this.rateLimitService = rateLimitService;
        this.sessionService = sessionService;
        this.cookieHelper = cookieHelper;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )
                .headers(headers -> headers
                        .xssProtection(HeadersConfigurer.XXssConfig::disable)
                        .frameOptions(HeadersConfigurer.FrameOptionsConfig::deny)
                        .contentSecurityPolicy(csp ->
                                csp.policyDirectives("default-src 'none'; frame-ancestors 'none'")
                        )
                        .httpStrictTransportSecurity(hsts -> hsts
                                .includeSubDomains(true)
                                .maxAgeInSeconds(31536000)
                        )
                )
                .authorizeHttpRequests(auth -> {
                    // Public endpoints
                    auth.requestMatchers(
                            "/actuator/health",
                            "/actuator/info",
                            "/error"
                    ).permitAll();

                    // Auth endpoints — always public (session login/logout/status)
                    auth.requestMatchers(
                            "/api/auth/login",
                            "/api/auth/logout",
                            "/api/auth/status"
                    ).permitAll();

                    // Twilio webhooks and escalation callbacks (protected by Twilio signature validation)
                    auth.requestMatchers("/api/telephony/webhooks/**", "/api/telephony/escalation/**").permitAll();

                    // Recording download — authentication is the signed JWT token parameter
                    auth.requestMatchers("/api/telephony/calls/*/recording/download").permitAll();

                    // Tenant creation is the signup bootstrap — no API key exists yet for a new tenant
                    auth.requestMatchers(HttpMethod.POST, "/api/tenants").permitAll();

                    // Sensitive actuator endpoints — deny all tenant-level access.
                    // Metrics expose JVM internals and business throughput; access is
                    // reserved for infrastructure (management port / ROLE_ADMIN, future).
                    if (apiProperties.security().requireApiKey()) {
                        auth.requestMatchers(
                                "/actuator/prometheus",
                                "/actuator/metrics",
                                "/actuator/metrics/**"
                        ).denyAll();
                    }

                    // All other endpoints require authentication if enabled
                    if (apiProperties.security().requireApiKey()) {
                        auth.anyRequest().authenticated();
                    } else {
                        auth.anyRequest().permitAll();
                    }
                })
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((_, response, _) -> {
                            cookieHelper.clearSessionCookie(response);
                            response.setStatus(401);
                            response.setContentType("application/json");
                            response.getWriter().write("{\"error\":\"Unauthorized\",\"message\":\"Session expired\"}");
                        })
                )
                .addFilterBefore(
                        cookieSessionAuthenticationFilter(),
                        UsernamePasswordAuthenticationFilter.class
                )
                .addFilterAfter(
                        apiKeyAuthenticationFilter(),
                        CookieSessionAuthenticationFilter.class
                )
                .addFilterAfter(
                        tenantContextFilter(),
                        ApiKeyAuthenticationFilter.class
                )
                .addFilterAfter(
                        rateLimitingFilter(),
                        TenantContextFilter.class
                );

        return http.build();
    }

    @Bean
    public CookieSessionAuthenticationFilter cookieSessionAuthenticationFilter() {
        return new CookieSessionAuthenticationFilter(sessionService, cookieHelper);
    }

    @Bean
    public ApiKeyAuthenticationFilter apiKeyAuthenticationFilter() {
        return new ApiKeyAuthenticationFilter(authenticationService, apiProperties);
    }

    @Bean
    public TenantContextFilter tenantContextFilter() {
        return new TenantContextFilter();
    }

    @Bean
    public RateLimitingFilter rateLimitingFilter() {
        return new RateLimitingFilter(rateLimitService, apiProperties);
    }
}
