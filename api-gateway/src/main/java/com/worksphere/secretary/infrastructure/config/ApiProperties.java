package com.worksphere.secretary.infrastructure.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Configuration properties for API-level settings.
 * Bound from application.yml with prefix "api".
 */
@ConfigurationProperties(prefix = "api")
@Validated
public record ApiProperties(
        Security security,
        RateLimiting rateLimiting,
        Cors cors,
        WebSocket webSocket
) {

    public record Security(
            @NotBlank String apiKeyHeader,
            Duration apiKeyTtl,
            boolean requireApiKey,
            @NotBlank String apiKeyHashSecret
    ) {
        public Security {
            if (apiKeyHeader == null) {
                apiKeyHeader = "X-API-Key";
            }
            if (apiKeyTtl == null) {
                apiKeyTtl = Duration.ofDays(365);
            }
        }
    }

    public record RateLimiting(
            boolean enabled,
            @Min(1) @Max(10000) int requestsPerMinute,
            @Min(1) @Max(100000) int requestsPerDay
    ) {
        public RateLimiting {
            if (!enabled) {
                requestsPerMinute = 1000;
                requestsPerDay = 10000;
            }
        }
    }

    public record Cors(
            boolean enabled,
            String[] allowedOrigins,
            String[] allowedMethods,
            String[] allowedHeaders
    ) {
        public Cors {
            if (allowedOrigins == null) {
                allowedOrigins = new String[]{"*"};
            }
            if (allowedMethods == null) {
                allowedMethods = new String[]{"GET", "POST", "PUT", "DELETE", "PATCH"};
            }
            if (allowedHeaders == null) {
                allowedHeaders = new String[]{"*"};
            }
        }
    }

    public record WebSocket(
            String[] allowedOrigins,
            boolean enableHandshakeLogging,
            boolean rejectBrowserOrigins
    ) {
        public WebSocket {
            if (allowedOrigins == null) {
                allowedOrigins = new String[0];
            }
        }
    }
}
