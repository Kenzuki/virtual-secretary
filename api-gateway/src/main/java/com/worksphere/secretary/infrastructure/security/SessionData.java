package com.worksphere.secretary.infrastructure.security;

import java.time.Instant;

/**
 * Session data stored as JSON in Redis.
 * Does NOT store the API key — session is the credential.
 */
public record SessionData(
        String tenantId,
        String tenantName,
        Instant createdAt,
        Instant expiresAt
) {
    public boolean isExpired() {
        return Instant.now().isAfter(expiresAt);
    }
}
