package com.worksphere.secretary.integration.domain;

import com.worksphere.secretary.domain.common.TenantId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OAuthTokenTest {

    private TenantId tenantId;
    private Instant expiresAt;

    @BeforeEach
    void setUp() {
        tenantId = TenantId.generate();
        expiresAt = Instant.now().plusSeconds(3600);
    }

    @Test
    @DisplayName("should create OAuthToken with all fields")
    void shouldCreateOAuthToken() {
        OAuthToken token = new OAuthToken(
                tenantId, CalendarProvider.GOOGLE_CALENDAR,
                "access-token-123", "refresh-token-456", expiresAt, "calendar.read"
        );

        assertThat(token.getTenantId()).isEqualTo(tenantId);
        assertThat(token.getProvider()).isEqualTo(CalendarProvider.GOOGLE_CALENDAR);
        assertThat(token.getAccessToken()).isEqualTo("access-token-123");
        assertThat(token.getRefreshToken()).isEqualTo("refresh-token-456");
        assertThat(token.getExpiresAt()).isEqualTo(expiresAt);
        assertThat(token.getScope()).isEqualTo("calendar.read");
        assertThat(token.getCreatedAt()).isNotNull();
        assertThat(token.getUpdatedAt()).isNotNull();
    }

    @Test
    @DisplayName("should throw for null tenantId")
    void shouldThrowForNullTenantId() {
        assertThatThrownBy(() -> new OAuthToken(
                null, CalendarProvider.GOOGLE_CALENDAR, "token", null, expiresAt, null
        ))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("should throw for null provider")
    void shouldThrowForNullProvider() {
        assertThatThrownBy(() -> new OAuthToken(
                tenantId, null, "token", null, expiresAt, null
        ))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("should throw for null accessToken")
    void shouldThrowForNullAccessToken() {
        assertThatThrownBy(() -> new OAuthToken(
                tenantId, CalendarProvider.GOOGLE_CALENDAR, null, null, expiresAt, null
        ))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("should update tokens")
    void shouldUpdateTokens() {
        OAuthToken token = new OAuthToken(
                tenantId, CalendarProvider.GOOGLE_CALENDAR,
                "old-access", "old-refresh", expiresAt, null
        );
        Instant newExpiry = Instant.now().plusSeconds(7200);

        token.updateTokens("new-access", "new-refresh", newExpiry, null);

        assertThat(token.getAccessToken()).isEqualTo("new-access");
        assertThat(token.getRefreshToken()).isEqualTo("new-refresh");
        assertThat(token.getExpiresAt()).isEqualTo(newExpiry);
    }

    @Test
    @DisplayName("should update scope when new scope is provided")
    void shouldUpdateScopeWhenNewScopeIsProvided() {
        OAuthToken token = new OAuthToken(
                tenantId, CalendarProvider.GOOGLE_CALENDAR,
                "access", "refresh", expiresAt, "calendar.read"
        );

        token.updateTokens("new-access", null, Instant.now().plusSeconds(7200), "calendar.read calendar.events");

        assertThat(token.getScope()).isEqualTo("calendar.read calendar.events");
    }

    @Test
    @DisplayName("should preserve scope when null is passed")
    void shouldPreserveScopeWhenNullIsPassed() {
        OAuthToken token = new OAuthToken(
                tenantId, CalendarProvider.GOOGLE_CALENDAR,
                "access", "refresh", expiresAt, "calendar.read"
        );

        token.updateTokens("new-access", null, Instant.now().plusSeconds(7200), null);

        assertThat(token.getScope()).isEqualTo("calendar.read");
    }

    @Test
    @DisplayName("should not overwrite refresh token with null on update")
    void shouldNotOverwriteRefreshTokenWithNull() {
        OAuthToken token = new OAuthToken(
                tenantId, CalendarProvider.GOOGLE_CALENDAR,
                "access", "original-refresh", expiresAt, null
        );

        token.updateTokens("new-access", null, Instant.now().plusSeconds(7200), null);

        assertThat(token.getRefreshToken()).isEqualTo("original-refresh");
    }

    @Test
    @DisplayName("should detect expired token")
    void shouldDetectExpiredToken() {
        OAuthToken expired = new OAuthToken(
                tenantId, CalendarProvider.GOOGLE_CALENDAR,
                "token", null, Instant.now().minusSeconds(60), null
        );

        assertThat(expired.isExpired(0)).isTrue();
    }

    @Test
    @DisplayName("should detect non-expired token")
    void shouldDetectNonExpiredToken() {
        OAuthToken valid = new OAuthToken(
                tenantId, CalendarProvider.GOOGLE_CALENDAR,
                "token", null, Instant.now().plusSeconds(3600), null
        );

        assertThat(valid.isExpired(0)).isFalse();
    }

    @Test
    @DisplayName("should detect token needing refresh within 5 minute buffer")
    void shouldDetectTokenNeedingRefresh() {
        OAuthToken almostExpired = new OAuthToken(
                tenantId, CalendarProvider.GOOGLE_CALENDAR,
                "token", null, Instant.now().plusSeconds(60), null
        );

        assertThat(almostExpired.needsRefresh()).isTrue();
    }

    @Test
    @DisplayName("should not need refresh when expiry is far in the future")
    void shouldNotNeedRefreshWhenExpiryIsFar() {
        OAuthToken valid = new OAuthToken(
                tenantId, CalendarProvider.GOOGLE_CALENDAR,
                "token", null, Instant.now().plusSeconds(3600), null
        );

        assertThat(valid.needsRefresh()).isFalse();
    }
}
