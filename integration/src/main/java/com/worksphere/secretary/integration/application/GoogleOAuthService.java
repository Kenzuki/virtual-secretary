package com.worksphere.secretary.integration.application;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.integration.config.GoogleOAuthProperties;
import com.worksphere.secretary.integration.domain.CalendarProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;

/**
 * Service for handling Google OAuth 2.0 authorization flow.
 */
@Service
public class GoogleOAuthService {

    private static final Logger logger = LoggerFactory.getLogger(GoogleOAuthService.class);
    private static final String GOOGLE_AUTH_ENDPOINT = "https://accounts.google.com/o/oauth2/v2/auth";
    private static final String GOOGLE_TOKEN_ENDPOINT = "https://oauth2.googleapis.com/token";

    private final GoogleOAuthProperties properties;
    private final OAuthTokenService tokenService;
    private final RestTemplate restTemplate;

    public GoogleOAuthService(GoogleOAuthProperties properties, OAuthTokenService tokenService) {
        this.properties = properties;
        this.tokenService = tokenService;
        this.restTemplate = new RestTemplate();
    }

    /**
     * Generates the OAuth authorization URL for a tenant to initiate the flow.
     */
    public Result<AuthorizationUrlData> getAuthorizationUrl(TenantId tenantId) {
        try {
            String state = generateState(tenantId);

            String authUrl = UriComponentsBuilder.fromUriString(GOOGLE_AUTH_ENDPOINT)
                .queryParam("client_id", properties.clientId())
                .queryParam("redirect_uri", properties.redirectUri())
                .queryParam("response_type", "code")
                .queryParam("scope", properties.getScopeString())
                .queryParam("state", state)
                .queryParam("access_type", "offline")
                .queryParam("prompt", "consent")
                .build()
                .toUriString();

            logger.info("Generated authorization URL for tenant={}", tenantId);
            return Result.success(new AuthorizationUrlData(authUrl, state));

        } catch (Exception e) {
            logger.error("Failed to generate authorization URL for tenant={}", tenantId, e);
            return Result.failure("Failed to generate authorization URL: " + e.getMessage());
        }
    }

    /**
     * Exchanges authorization code for access and refresh tokens.
     */
    public Result<Void> handleCallback(String code, String state) {
        try {
            TenantId tenantId = extractTenantIdFromState(state);

            TokenResponse tokenResponse = exchangeCodeForTokens(code);

            Result<com.worksphere.secretary.integration.domain.OAuthToken> storeResult =
                tokenService.storeToken(
                    tenantId,
                    CalendarProvider.GOOGLE_CALENDAR,
                    tokenResponse.accessToken(),
                    tokenResponse.refreshToken(),
                    tokenResponse.expiresIn(),
                    tokenResponse.scope()
                );

            if (storeResult.isFailure()) {
                return Result.failure(storeResult.getError().orElse("Unknown error storing token"));
            }

            logger.info("Successfully completed OAuth flow for tenant={}", tenantId);
            return Result.success(null);

        } catch (Exception e) {
            logger.error("Failed to handle OAuth callback", e);
            return Result.failure("OAuth callback failed: " + e.getMessage());
        }
    }

    /**
     * Exchanges authorization code for tokens via Google's token endpoint.
     */
    private TokenResponse exchangeCodeForTokens(String code) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("code", code);
        body.add("client_id", properties.clientId());
        body.add("client_secret", properties.clientSecret());
        body.add("redirect_uri", properties.redirectUri());
        body.add("grant_type", "authorization_code");

        HttpEntity<MultiValueMap<String, String>> request = new HttpEntity<>(body, headers);

        var response = restTemplate.exchange(
            GOOGLE_TOKEN_ENDPOINT,
            HttpMethod.POST,
            request,
            Map.class
        );

        if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
            throw new RuntimeException("Token exchange failed with status: " + response.getStatusCode());
        }

        @SuppressWarnings("unchecked")
        Map<String, Object> responseBody = response.getBody();

        return new TokenResponse(
            (String) responseBody.get("access_token"),
            (String) responseBody.get("refresh_token"),
            ((Number) responseBody.getOrDefault("expires_in", 3600)).longValue(),
            (String) responseBody.get("scope")
        );
    }

    /**
     * Generates a state parameter that encodes the tenant ID for validation.
     */
    private String generateState(TenantId tenantId) {
        String stateData = tenantId.value().toString() + ":" + UUID.randomUUID();
        return Base64.getUrlEncoder().encodeToString(stateData.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Extracts tenant ID from the state parameter.
     */
    private TenantId extractTenantIdFromState(String state) {
        try {
            String decoded = new String(Base64.getUrlDecoder().decode(state), StandardCharsets.UTF_8);
            String tenantIdString = decoded.split(":")[0];
            return TenantId.of(tenantIdString);
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid state parameter", e);
        }
    }

    /**
     * Data class for authorization URL response.
     */
    public record AuthorizationUrlData(String url, String state) {}

    /**
     * Internal record for token exchange response.
     */
    private record TokenResponse(
        String accessToken,
        String refreshToken,
        Long expiresIn,
        String scope
    ) {}
}
