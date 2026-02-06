package com.worksphere.secretary.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;

/**
 * CORS configuration for the API Gateway.
 * Reads settings from ApiProperties and exposes a CorsConfigurationSource bean
 * for Spring Security integration.
 */
@Configuration
public class CorsConfiguration {

    private final ApiProperties apiProperties;

    public CorsConfiguration(ApiProperties apiProperties) {
        this.apiProperties = apiProperties;
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        if (!apiProperties.cors().enabled()) {
            // CORS disabled - return empty configuration
            return request -> null;
        }

        org.springframework.web.cors.CorsConfiguration configuration = new org.springframework.web.cors.CorsConfiguration();

        // Allowed origins
        configuration.setAllowedOrigins(Arrays.asList(apiProperties.cors().allowedOrigins()));

        // Allowed methods
        configuration.setAllowedMethods(Arrays.asList(apiProperties.cors().allowedMethods()));

        // Allowed headers
        configuration.setAllowedHeaders(Arrays.asList(apiProperties.cors().allowedHeaders()));

        // Allow credentials (cookies, authorization headers, etc.)
        configuration.setAllowCredentials(true);

        // Expose X-API-Key header to frontend
        configuration.addExposedHeader("X-API-Key");

        // Cache preflight response for 1 hour
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();

        // Apply to all API and actuator endpoints
        source.registerCorsConfiguration("/api/**", configuration);
        source.registerCorsConfiguration("/actuator/**", configuration);

        return source;
    }
}
