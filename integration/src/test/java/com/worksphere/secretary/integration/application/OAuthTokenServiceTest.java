package com.worksphere.secretary.integration.application;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.integration.domain.CalendarProvider;
import com.worksphere.secretary.integration.domain.OAuthToken;
import com.worksphere.secretary.integration.config.GoogleOAuthProperties;
import com.worksphere.secretary.integration.infrastructure.persistence.OAuthTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OAuthTokenServiceTest {

    @Mock
    private OAuthTokenRepository tokenRepository;

    @Mock
    private GoogleOAuthProperties oAuthProperties;

    @Mock
    private RestTemplate restTemplate;

    private OAuthTokenService service;

    private TenantId tenantId;
    private CalendarProvider provider;

    @BeforeEach
    void setUp() {
        service = new OAuthTokenService(tokenRepository, oAuthProperties, restTemplate);
        tenantId = TenantId.generate();
        provider = CalendarProvider.GOOGLE_CALENDAR;
    }

    @Test
    @DisplayName("storeToken should save new token when none exists")
    void storeTokenShouldSaveNewToken() {
        when(tokenRepository.findByTenantIdAndProvider(tenantId, provider)).thenReturn(Optional.empty());
        OAuthToken savedToken = new OAuthToken(
                tenantId, provider, "access-token", "refresh-token",
                Instant.now().plusSeconds(3600), "calendar"
        );
        when(tokenRepository.save(any(OAuthToken.class))).thenReturn(savedToken);

        Result<OAuthToken> result = service.storeToken(
                tenantId, provider, "access-token", "refresh-token", 3600L, "calendar"
        );

        assertThat(result.isSuccess()).isTrue();
        verify(tokenRepository).save(any(OAuthToken.class));
    }

    @Test
    @DisplayName("storeToken should update existing token when one exists")
    void storeTokenShouldUpdateExistingToken() {
        OAuthToken existingToken = new OAuthToken(
                tenantId, provider, "old-token", "old-refresh",
                Instant.now().plusSeconds(3600), "calendar"
        );
        when(tokenRepository.findByTenantIdAndProvider(tenantId, provider)).thenReturn(Optional.of(existingToken));
        when(tokenRepository.save(any(OAuthToken.class))).thenReturn(existingToken);

        Result<OAuthToken> result = service.storeToken(
                tenantId, provider, "new-token", "new-refresh", 7200L, "calendar calendar.events"
        );

        assertThat(result.isSuccess()).isTrue();
        assertThat(existingToken.getAccessToken()).isEqualTo("new-token");
        assertThat(existingToken.getScope()).isEqualTo("calendar calendar.events");
        verify(tokenRepository).save(existingToken);
    }

    @Test
    @DisplayName("getValidAccessToken should return current token when not expired")
    void getValidAccessTokenShouldReturnCurrentTokenWhenNotExpired() {
        OAuthToken validToken = new OAuthToken(
                tenantId, provider, "valid-access-token", "refresh-token",
                Instant.now().plusSeconds(3600), "calendar"
        );
        when(tokenRepository.findByTenantIdAndProvider(tenantId, provider)).thenReturn(Optional.of(validToken));

        Result<String> result = service.getValidAccessToken(tenantId, provider);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isPresent();
        assertThat(result.getValue().get()).isEqualTo("valid-access-token");
    }

    @Test
    @DisplayName("getValidAccessToken should return failure when no token found")
    void getValidAccessTokenShouldReturnFailureWhenNoToken() {
        when(tokenRepository.findByTenantIdAndProvider(tenantId, provider)).thenReturn(Optional.empty());

        Result<String> result = service.getValidAccessToken(tenantId, provider);

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent();
    }

    @Test
    @DisplayName("revokeAccess should revoke token on Google and delete from repository")
    void revokeAccessShouldDeleteToken() {
        OAuthToken token = new OAuthToken(
                tenantId, provider, "access-token", "refresh-token",
                Instant.now().plusSeconds(3600), "calendar"
        );
        when(tokenRepository.findByTenantIdAndProvider(tenantId, provider)).thenReturn(Optional.of(token));
        when(restTemplate.exchange(eq("https://oauth2.googleapis.com/revoke"), eq(HttpMethod.POST),
                any(HttpEntity.class), eq(Void.class)))
                .thenReturn(new ResponseEntity<>(HttpStatus.OK));

        Result<Void> result = service.revokeAccess(tenantId, provider);

        assertThat(result.isSuccess()).isTrue();
        verify(restTemplate).exchange(eq("https://oauth2.googleapis.com/revoke"), eq(HttpMethod.POST),
                any(HttpEntity.class), eq(Void.class));
        verify(tokenRepository).deleteByTenantIdAndProvider(tenantId, provider);
    }

    @Test
    @DisplayName("revokeAccess should still delete locally when Google revocation fails")
    void revokeAccessShouldStillDeleteLocallyWhenGoogleRevocationFails() {
        OAuthToken token = new OAuthToken(
                tenantId, provider, "access-token", "refresh-token",
                Instant.now().plusSeconds(3600), "calendar"
        );
        when(tokenRepository.findByTenantIdAndProvider(tenantId, provider)).thenReturn(Optional.of(token));
        when(restTemplate.exchange(eq("https://oauth2.googleapis.com/revoke"), eq(HttpMethod.POST),
                any(HttpEntity.class), eq(Void.class)))
                .thenThrow(new RuntimeException("Google unavailable"));

        Result<Void> result = service.revokeAccess(tenantId, provider);

        assertThat(result.isSuccess()).isTrue();
        verify(tokenRepository).deleteByTenantIdAndProvider(tenantId, provider);
    }

    @Test
    @DisplayName("revokeAccess should succeed without calling Google when no token exists")
    void revokeAccessShouldSucceedWhenNoTokenExists() {
        when(tokenRepository.findByTenantIdAndProvider(tenantId, provider)).thenReturn(Optional.empty());

        Result<Void> result = service.revokeAccess(tenantId, provider);

        assertThat(result.isSuccess()).isTrue();
        verifyNoInteractions(restTemplate);
        verify(tokenRepository).deleteByTenantIdAndProvider(tenantId, provider);
    }

    @Test
    @DisplayName("hasActiveConnection should return false when no token exists")
    void hasActiveConnectionShouldReturnFalseWhenNoToken() {
        when(tokenRepository.findByTenantIdAndProvider(tenantId, provider)).thenReturn(Optional.empty());

        boolean result = service.hasActiveConnection(tenantId, provider);

        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("hasActiveConnection should return true when token is not expired")
    void hasActiveConnectionShouldReturnTrueWhenTokenIsValid() {
        OAuthToken validToken = new OAuthToken(
                tenantId, provider, "access-token", "refresh-token",
                Instant.now().plusSeconds(3600), "calendar"
        );
        when(tokenRepository.findByTenantIdAndProvider(tenantId, provider)).thenReturn(Optional.of(validToken));

        boolean result = service.hasActiveConnection(tenantId, provider);

        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("hasActiveConnection should return true when token is expired but has refresh token")
    void hasActiveConnectionShouldReturnTrueWhenExpiredWithRefreshToken() {
        OAuthToken expiredWithRefresh = new OAuthToken(
                tenantId, provider, "access-token", "refresh-token",
                Instant.now().minusSeconds(3600), "calendar"
        );
        when(tokenRepository.findByTenantIdAndProvider(tenantId, provider)).thenReturn(Optional.of(expiredWithRefresh));

        boolean result = service.hasActiveConnection(tenantId, provider);

        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("hasActiveConnection should return false when token is expired and has no refresh token")
    void hasActiveConnectionShouldReturnFalseWhenExpiredWithoutRefreshToken() {
        OAuthToken expiredNoRefresh = new OAuthToken(
                tenantId, provider, "access-token", null,
                Instant.now().minusSeconds(3600), "calendar"
        );
        when(tokenRepository.findByTenantIdAndProvider(tenantId, provider)).thenReturn(Optional.of(expiredNoRefresh));

        boolean result = service.hasActiveConnection(tenantId, provider);

        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("storeToken should return failure when repository throws exception")
    void storeTokenShouldReturnFailureOnException() {
        when(tokenRepository.findByTenantIdAndProvider(tenantId, provider))
                .thenThrow(new RuntimeException("DB error"));

        Result<OAuthToken> result = service.storeToken(
                tenantId, provider, "token", "refresh", 3600L, "scope"
        );

        assertThat(result.isFailure()).isTrue();
    }

    @Test
    @DisplayName("revokeAccess should return failure when repository throws exception")
    void revokeAccessShouldReturnFailureOnException() {
        when(tokenRepository.findByTenantIdAndProvider(tenantId, provider)).thenReturn(Optional.empty());
        doThrow(new RuntimeException("DB error"))
                .when(tokenRepository).deleteByTenantIdAndProvider(tenantId, provider);

        Result<Void> result = service.revokeAccess(tenantId, provider);

        assertThat(result.isFailure()).isTrue();
    }

    @Test
    @DisplayName("getValidAccessToken should preserve existing refresh token when Google omits it")
    void getValidAccessTokenShouldPreserveExistingRefreshTokenWhenGoogleOmitsIt() {
        OAuthToken token = new OAuthToken(
                tenantId, provider, "old-access-token", "original-refresh-token",
                Instant.now().plusSeconds(60), "calendar"
        );
        when(tokenRepository.findByTenantIdAndProvider(tenantId, provider)).thenReturn(Optional.of(token));

        GoogleTokenApiResponse apiResponse = new GoogleTokenApiResponse("new-access-token", null, 3600L, null);
        // refresh_token deliberately absent — Google's normal behaviour on refresh
        when(restTemplate.exchange(any(String.class), eq(HttpMethod.POST), any(HttpEntity.class), eq(GoogleTokenApiResponse.class)))
                .thenReturn(new ResponseEntity<>(apiResponse, HttpStatus.OK));
        when(tokenRepository.save(any(OAuthToken.class))).thenReturn(token);

        Result<String> result = service.getValidAccessToken(tenantId, provider);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isPresent();
        assertThat(result.getValue().get()).isEqualTo("new-access-token");
        assertThat(token.getRefreshToken()).isEqualTo("original-refresh-token");
    }

    @Test
    @DisplayName("getValidAccessToken should update refresh token when Google returns a new one")
    void getValidAccessTokenShouldUpdateRefreshTokenWhenGoogleReturnsNewOne() {
        OAuthToken token = new OAuthToken(
                tenantId, provider, "old-access-token", "old-refresh-token",
                Instant.now().plusSeconds(60), "calendar"
        );
        when(tokenRepository.findByTenantIdAndProvider(tenantId, provider)).thenReturn(Optional.of(token));

        GoogleTokenApiResponse apiResponse = new GoogleTokenApiResponse("new-access-token", "new-refresh-token", 3600L, null);
        when(restTemplate.exchange(any(String.class), eq(HttpMethod.POST), any(HttpEntity.class), eq(GoogleTokenApiResponse.class)))
                .thenReturn(new ResponseEntity<>(apiResponse, HttpStatus.OK));
        when(tokenRepository.save(any(OAuthToken.class))).thenReturn(token);

        Result<String> result = service.getValidAccessToken(tenantId, provider);

        assertThat(result.isSuccess()).isTrue();
        assertThat(token.getRefreshToken()).isEqualTo("new-refresh-token");
    }

    @Test
    @DisplayName("getValidAccessToken should return failure when token has no refresh token")
    void getValidAccessTokenShouldReturnFailureWhenTokenHasNoRefreshToken() {
        OAuthToken token = new OAuthToken(
                tenantId, provider, "access-token", null,
                Instant.now().plusSeconds(60), "calendar"
        );
        when(tokenRepository.findByTenantIdAndProvider(tenantId, provider)).thenReturn(Optional.of(token));

        Result<String> result = service.getValidAccessToken(tenantId, provider);

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent();
        verifyNoInteractions(restTemplate);
    }

    @Test
    @DisplayName("getValidAccessToken should trigger refresh when token is expiring")
    void getValidAccessTokenShouldTriggerRefreshWhenTokenIsExpiring() {
        OAuthToken expiringToken = new OAuthToken(
                tenantId, provider, "old-access-token", "refresh-token",
                Instant.now().plusSeconds(60), "calendar"  // within 5-minute buffer
        );
        when(tokenRepository.findByTenantIdAndProvider(tenantId, provider))
                .thenReturn(Optional.of(expiringToken));

        GoogleTokenApiResponse apiResponse = new GoogleTokenApiResponse("refreshed-access-token", null, 3600L, null);
        when(restTemplate.exchange(any(String.class), eq(HttpMethod.POST), any(HttpEntity.class), eq(GoogleTokenApiResponse.class)))
                .thenReturn(new ResponseEntity<>(apiResponse, HttpStatus.OK));
        when(tokenRepository.save(any(OAuthToken.class))).thenReturn(expiringToken);

        Result<String> result = service.getValidAccessToken(tenantId, provider);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isPresent();
        assertThat(result.getValue().get()).isEqualTo("refreshed-access-token");
        verify(restTemplate).exchange(any(String.class), eq(HttpMethod.POST), any(HttpEntity.class), eq(GoogleTokenApiResponse.class));
    }
}
