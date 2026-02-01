package com.worksphere.secretary.integration.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * Configuration properties for Google OAuth 2.0 integration.
 */
@ConfigurationProperties(prefix = "integration.google.oauth2")
public record GoogleOAuthProperties(
    String clientId,
    String clientSecret,
    String redirectUri,
    List<String> scopes,
    String authorizationUri,
    String tokenUri,
    String userInfoUri
) {
    public GoogleOAuthProperties {
        if (clientId == null || clientId.isBlank()) {
            throw new IllegalArgumentException("Google OAuth client ID must be configured");
        }
        if (clientSecret == null || clientSecret.isBlank()) {
            throw new IllegalArgumentException("Google OAuth client secret must be configured");
        }
        if (scopes == null || scopes.isEmpty()) {
            scopes = List.of(
                "https://www.googleapis.com/auth/calendar",
                "https://www.googleapis.com/auth/calendar.events"
            );
        }
    }

    public String getScopeString() {
        return String.join(" ", scopes);
    }
}
