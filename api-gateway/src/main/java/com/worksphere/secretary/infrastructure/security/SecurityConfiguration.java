package com.worksphere.secretary.infrastructure.security;

import com.worksphere.secretary.infrastructure.config.ApiProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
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
 * Configures API key authentication and endpoint access rules.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfiguration {

    private final ApiKeyAuthenticationService authenticationService;
    private final ApiProperties apiProperties;
    private final CorsConfigurationSource corsConfigurationSource;
    private final RateLimitService rateLimitService;

    public SecurityConfiguration(
            ApiKeyAuthenticationService authenticationService,
            ApiProperties apiProperties,
            CorsConfigurationSource corsConfigurationSource,
            RateLimitService rateLimitService
    ) {
        this.authenticationService = authenticationService;
        this.apiProperties = apiProperties;
        this.corsConfigurationSource = corsConfigurationSource;
        this.rateLimitService = rateLimitService;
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
                        .xssProtection(HeadersConfigurer.XXssConfig::disable)  // Disable legacy XSS filter
                        .frameOptions(HeadersConfigurer.FrameOptionsConfig::deny)  // Prevent clickjacking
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

                    // Twilio webhooks and escalation callbacks (protected by Twilio signature validation)
                    auth.requestMatchers("/api/telephony/webhooks/**", "/api/telephony/escalation/**").permitAll();

                    // All other endpoints require API key if enabled
                    if (apiProperties.security().requireApiKey()) {
                        auth.anyRequest().authenticated();
                    } else {
                        auth.anyRequest().permitAll();
                    }
                })
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((_, response, _) -> {
                            response.setStatus(401);
                            response.setContentType("application/json");
                            response.getWriter().write("{\"error\":\"Unauthorized\",\"message\":\"Authentication required\"}");
                        })
                )
                .addFilterBefore(
                        apiKeyAuthenticationFilter(),
                        UsernamePasswordAuthenticationFilter.class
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
