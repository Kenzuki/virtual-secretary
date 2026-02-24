package com.worksphere.secretary.integration.domain;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.integration.infrastructure.security.EncryptedStringConverter;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.Objects;

/**
 * Entity representing OAuth 2.0 tokens for calendar integrations.
 * Stores access tokens, refresh tokens, and expiration metadata per tenant.
 */
@jakarta.persistence.Entity
@Table(name = "oauth_tokens", indexes = {
    @Index(name = "idx_oauth_tokens_tenant_provider", columnList = "tenant_id, provider", unique = true)
})
public class OAuthToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "tenant_id", nullable = false))
    private TenantId tenantId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private CalendarProvider provider;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(nullable = false, columnDefinition = "TEXT")
    private String accessToken;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(columnDefinition = "TEXT")
    private String refreshToken;

    @Column(nullable = false)
    private Instant expiresAt;

    @Column(length = 500)
    private String scope;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    protected OAuthToken() {
        super();
        // JPA requirement
    }

    public OAuthToken(
            TenantId tenantId,
            CalendarProvider provider,
            String accessToken,
            String refreshToken,
            Instant expiresAt,
            String scope
    ) {
        this.tenantId = Objects.requireNonNull(tenantId, "tenantId cannot be null");
        this.provider = Objects.requireNonNull(provider, "provider cannot be null");
        this.accessToken = Objects.requireNonNull(accessToken, "accessToken cannot be null");
        this.refreshToken = refreshToken;
        this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt cannot be null");
        this.scope = scope;

        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    /**
     * Updates the access token after a refresh or re-authorization operation.
     * Pass {@code null} for {@code newScope} to preserve the existing scope.
     */
    public void updateTokens(String newAccessToken, String newRefreshToken, Instant newExpiresAt, String newScope) {
        this.accessToken = Objects.requireNonNull(newAccessToken, "newAccessToken cannot be null");
        if (newRefreshToken != null) {
            this.refreshToken = newRefreshToken;
        }
        this.expiresAt = Objects.requireNonNull(newExpiresAt, "newExpiresAt cannot be null");
        if (newScope != null) {
            this.scope = newScope;
        }
        this.updatedAt = Instant.now();
    }

    /**
     * Checks if the access token has expired or will expire within the given buffer.
     */
    public boolean isExpired(int bufferSeconds) {
        Instant threshold = Instant.now().plusSeconds(bufferSeconds);
        return expiresAt.isBefore(threshold);
    }

    /**
     * Checks if the token needs refresh (expired or expiring within 5 minutes).
     */
    public boolean needsRefresh() {
        return isExpired(300); // 5 minutes buffer
    }

    public Long getId() {
        return id;
    }

    public TenantId getTenantId() {
        return tenantId;
    }

    public CalendarProvider getProvider() {
        return provider;
    }

    public String getAccessToken() {
        return accessToken;
    }

    public String getRefreshToken() {
        return refreshToken;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public String getScope() {
        return scope;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }
}
