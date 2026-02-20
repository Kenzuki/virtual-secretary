package com.worksphere.secretary.infrastructure.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Configuration properties for httpOnly cookie sessions.
 */
@ConfigurationProperties(prefix = "api.session")
public record SessionProperties(
        Duration ttl,
        String cookieName,
        boolean secureCookie,
        String cookiePath,
        String sameSite
) {
    public SessionProperties {
        if (ttl == null) ttl = Duration.ofHours(24);
        if (cookieName == null) cookieName = "VSEC_SESSION";
        if (cookiePath == null) cookiePath = "/";
        if (sameSite == null) sameSite = "Strict";
    }
}
