package com.worksphere.secretary.infrastructure.security;

/**
 * Principal representing an authenticated API key.
 * Contains tenant information for multi-tenancy.
 */
public record ApiKeyPrincipal(
        String apiKey,
        String tenantId,
        String tenantName
) {
}
