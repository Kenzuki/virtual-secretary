package com.worksphere.secretary.integration.application;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.integration.config.GoogleOAuthProperties;
import com.worksphere.secretary.integration.domain.CalendarProvider;
import com.worksphere.secretary.integration.domain.OAuthToken;
import com.worksphere.secretary.integration.infrastructure.persistence.OAuthTokenRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Application service for managing OAuth tokens.
 * Handles token storage, refresh, and validation.
 */
@Service
public class OAuthTokenService {

    private static final Logger logger = LoggerFactory.getLogger(OAuthTokenService.class);
    private static final String GOOGLE_TOKEN_ENDPOINT = "https://oauth2.googleapis.com/token";
    private static final String GOOGLE_REVOKE_ENDPOINT = "https://oauth2.googleapis.com/revoke";

    private final OAuthTokenRepository tokenRepository;
    private final GoogleOAuthProperties oAuthProperties;
    private final RestTemplate restTemplate;

    @Autowired
    public OAuthTokenService(OAuthTokenRepository tokenRepository,
                             GoogleOAuthProperties oAuthProperties,
                             @Qualifier("googleOAuthRestTemplate") RestTemplate restTemplate) {
        this.tokenRepository = tokenRepository;
        this.oAuthProperties = oAuthProperties;
        this.restTemplate = restTemplate;
    }

    /**
     * Stores or updates OAuth token for a tenant.
     */
    @Transactional
    public Result<OAuthToken> storeToken(
            TenantId tenantId,
            CalendarProvider provider,
            String accessToken,
            String refreshToken,
            Long expiresInSeconds,
            String scope
    ) {
        try {
            Instant expiresAt = Instant.now().plusSeconds(
                Objects.requireNonNullElse(expiresInSeconds, 3600L)
            );

            Optional<OAuthToken> existing = tokenRepository.findByTenantIdAndProvider(tenantId, provider);

            OAuthToken token;
            if (existing.isPresent()) {
                token = existing.get();
                token.updateTokens(accessToken, refreshToken, expiresAt, scope);
                logger.info("Updated OAuth token for tenant={}, provider={}", tenantId, provider);
            } else {
                token = new OAuthToken(tenantId, provider, accessToken, refreshToken, expiresAt, scope);
                logger.info("Created new OAuth token for tenant={}, provider={}", tenantId, provider);
            }

            OAuthToken saved = tokenRepository.save(token);
            return Result.success(saved);

        } catch (Exception e) {
            logger.error("Failed to store OAuth token for tenant={}, provider={}", tenantId, provider, e);
            return Result.failure("Failed to store OAuth token: " + e.getMessage());
        }
    }

    /**
     * Retrieves a valid access token for a tenant, refreshing if necessary.
     */
    @Transactional
    public Result<String> getValidAccessToken(TenantId tenantId, CalendarProvider provider) {
        Optional<OAuthToken> tokenOpt = tokenRepository.findByTenantIdAndProvider(tenantId, provider);

        if (tokenOpt.isEmpty()) {
            return Result.failure("No OAuth token found for tenant");
        }

        OAuthToken token = tokenOpt.get();

        if (token.needsRefresh()) {
            return refreshAccessToken(token);
        }

        return Result.success(token.getAccessToken());
    }

    /**
     * Refreshes an expired access token using the refresh token.
     */
    @Transactional
    public Result<String> refreshAccessToken(OAuthToken token) {
        if (token.getRefreshToken() == null) {
            logger.error("No refresh token available for tenant={}, provider={}",
                token.getTenantId(), token.getProvider());
            return Result.failure("No refresh token available");
        }

        try {
            logger.info("Refreshing access token for tenant={}, provider={}",
                token.getTenantId(), token.getProvider());

            RefreshTokenResponse response = performTokenRefresh(token.getRefreshToken());

            token.updateTokens(
                response.accessToken(),
                response.refreshToken(),
                Instant.now().plusSeconds(response.expiresIn()),
                null   // scope unchanged on refresh
            );

            tokenRepository.save(token);

            logger.info("Successfully refreshed access token for tenant={}, provider={}",
                token.getTenantId(), token.getProvider());

            return Result.success(response.accessToken());

        } catch (Exception e) {
            logger.error("Failed to refresh access token for tenant={}, provider={}",
                token.getTenantId(), token.getProvider(), e);
            return Result.failure("Token refresh failed: " + e.getMessage());
        }
    }

    /**
     * Performs the actual HTTP request to refresh the token.
     */
    private RefreshTokenResponse performTokenRefresh(String refreshToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("grant_type", "refresh_token");
        body.add("refresh_token", refreshToken);
        body.add("client_id", oAuthProperties.clientId());
        body.add("client_secret", oAuthProperties.clientSecret());

        HttpEntity<MultiValueMap<String, String>> request = new HttpEntity<>(body, headers);

        var response = restTemplate.exchange(
            GOOGLE_TOKEN_ENDPOINT,
            HttpMethod.POST,
            request,
            Map.class
        );

        if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
            throw new RuntimeException("Token refresh failed with status: " + response.getStatusCode());
        }

        @SuppressWarnings("unchecked")
        Map<String, Object> responseBody = response.getBody();

        return new RefreshTokenResponse(
            (String) responseBody.get("access_token"),
            (String) responseBody.get("refresh_token"),
            ((Number) responseBody.getOrDefault("expires_in", 3600)).longValue()
        );
    }

    /**
     * Revokes OAuth access for a tenant.
     * Also calls Google's token revocation endpoint (best-effort — local deletion always proceeds).
     */
    @Transactional
    public Result<Void> revokeAccess(TenantId tenantId, CalendarProvider provider) {
        try {
            Optional<OAuthToken> tokenOpt = tokenRepository.findByTenantIdAndProvider(tenantId, provider);
            tokenOpt.ifPresent(this::revokeTokenOnGoogle);

            tokenRepository.deleteByTenantIdAndProvider(tenantId, provider);
            logger.info("Revoked OAuth access for tenant={}, provider={}", tenantId, provider);
            return Result.success(null);
        } catch (Exception e) {
            logger.error("Failed to revoke OAuth access for tenant={}, provider={}", tenantId, provider, e);
            return Result.failure("Failed to revoke access: " + e.getMessage());
        }
    }

    /**
     * Calls Google's token revocation endpoint (best-effort — errors are logged, not propagated).
     * Prefers revoking the refresh token; falls back to the access token.
     */
    private void revokeTokenOnGoogle(OAuthToken token) {
        String tokenToRevoke = token.getRefreshToken() != null
                ? token.getRefreshToken()
                : token.getAccessToken();

        if (tokenToRevoke == null) {
            logger.warn("No token available to revoke on Google for tenant={}", token.getTenantId());
            return;
        }

        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

            MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
            body.add("token", tokenToRevoke);

            HttpEntity<MultiValueMap<String, String>> request = new HttpEntity<>(body, headers);

            ResponseEntity<Void> response = restTemplate.exchange(
                    GOOGLE_REVOKE_ENDPOINT,
                    HttpMethod.POST,
                    request,
                    Void.class
            );

            if (response.getStatusCode().is2xxSuccessful()) {
                logger.info("Successfully revoked token on Google for tenant={}", token.getTenantId());
            } else {
                logger.warn("Unexpected status {} when revoking token on Google for tenant={}",
                        response.getStatusCode(), token.getTenantId());
            }
        } catch (Exception e) {
            logger.warn("Failed to revoke token on Google for tenant={} (proceeding with local deletion): {}",
                    token.getTenantId(), e.getMessage());
        }
    }

    /**
     * Checks if a tenant has an active OAuth connection.
     */
    public boolean hasActiveConnection(TenantId tenantId, CalendarProvider provider) {
        return tokenRepository.findByTenantIdAndProvider(tenantId, provider)
            .map(token -> !token.isExpired(0) || token.getRefreshToken() != null)
            .orElse(false);
    }

    /**
     * Internal record for token refresh response.
     */
    private record RefreshTokenResponse(
        String accessToken,
        String refreshToken,
        Long expiresIn
    ) {}
}
