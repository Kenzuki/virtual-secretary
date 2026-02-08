package com.worksphere.secretary.integration.application;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.integration.config.GoogleOAuthProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
class GoogleOAuthServiceTest {

    @Mock
    private OAuthTokenService tokenService;

    private GoogleOAuthService service;

    private TenantId tenantId;
    private GoogleOAuthProperties properties;

    @BeforeEach
    void setUp() {
        properties = new GoogleOAuthProperties(
                "test-client-id",
                "test-client-secret",
                "https://example.com/callback",
                List.of("https://www.googleapis.com/auth/calendar"),
                null,
                null,
                null
        );
        service = new GoogleOAuthService(properties, tokenService);
        tenantId = TenantId.generate();
    }

    @Test
    @DisplayName("getAuthorizationUrl should generate URL containing client_id")
    void getAuthorizationUrlShouldContainClientId() {
        Result<GoogleOAuthService.AuthorizationUrlData> result = service.getAuthorizationUrl(tenantId);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isPresent();
        assertThat(result.getValue().get().url()).contains("client_id=test-client-id");
    }

    @Test
    @DisplayName("getAuthorizationUrl should encode tenantId in state parameter")
    void getAuthorizationUrlShouldEncodeTenantIdInState() {
        Result<GoogleOAuthService.AuthorizationUrlData> result = service.getAuthorizationUrl(tenantId);

        assertThat(result.isSuccess()).isTrue();
        String state = result.getValue().get().state();
        String decoded = new String(Base64.getUrlDecoder().decode(state), StandardCharsets.UTF_8);
        assertThat(decoded).startsWith(tenantId.value().toString() + ":");
    }

    @Test
    @DisplayName("getAuthorizationUrl should include redirect_uri in URL")
    void getAuthorizationUrlShouldIncludeRedirectUri() {
        Result<GoogleOAuthService.AuthorizationUrlData> result = service.getAuthorizationUrl(tenantId);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue().get().url()).contains("redirect_uri=");
    }

    @Test
    @DisplayName("getAuthorizationUrl should request offline access")
    void getAuthorizationUrlShouldRequestOfflineAccess() {
        Result<GoogleOAuthService.AuthorizationUrlData> result = service.getAuthorizationUrl(tenantId);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue().get().url()).contains("access_type=offline");
    }

    @Test
    @DisplayName("handleCallback should return failure with invalid state parameter")
    void handleCallbackShouldReturnFailureWithInvalidState() {
        Result<Void> result = service.handleCallback("auth-code", "invalid-base64-state!!!");

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent();
    }

    @Test
    @DisplayName("handleCallback should return failure when state has wrong format")
    void handleCallbackShouldReturnFailureWhenStateHasWrongFormat() {
        // State without the ":" separator to produce a valid base64 but invalid tenant ID
        String badState = Base64.getUrlEncoder().encodeToString("not-a-uuid".getBytes(StandardCharsets.UTF_8));

        Result<Void> result = service.handleCallback("some-code", badState);

        assertThat(result.isFailure()).isTrue();
    }
}
