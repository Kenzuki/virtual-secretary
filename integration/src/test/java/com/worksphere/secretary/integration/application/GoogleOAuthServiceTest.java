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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
class GoogleOAuthServiceTest {

    @Mock
    private OAuthTokenService tokenService;

    private GoogleOAuthService service;

    private TenantId tenantId;

    @BeforeEach
    void setUp() {
        GoogleOAuthProperties properties = new GoogleOAuthProperties(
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
    @DisplayName("getAuthorizationUrl should encode tenantId in state parameter with HMAC signature")
    void getAuthorizationUrlShouldEncodeTenantIdInState() {
        Result<GoogleOAuthService.AuthorizationUrlData> result = service.getAuthorizationUrl(tenantId);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isPresent();

        String state = result.getValue().get().state();
        String decoded = new String(Base64.getUrlDecoder().decode(state), StandardCharsets.UTF_8);
        assertThat(decoded).startsWith(tenantId.value().toString() + ":");
        int dotIdx = decoded.lastIndexOf('.');
        assertThat(dotIdx).isGreaterThan(0);
        String sig = decoded.substring(dotIdx + 1);
        assertThat(sig).hasSize(64);
        assertThat(sig).matches("[0-9a-f]+");
    }

    @Test
    @DisplayName("getAuthorizationUrl should include redirect_uri in URL")
    void getAuthorizationUrlShouldIncludeRedirectUri() {
        Result<GoogleOAuthService.AuthorizationUrlData> result = service.getAuthorizationUrl(tenantId);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isPresent();
        assertThat(result.getValue().get().url()).contains("redirect_uri=");
    }

    @Test
    @DisplayName("getAuthorizationUrl should request offline access")
    void getAuthorizationUrlShouldRequestOfflineAccess() {
        Result<GoogleOAuthService.AuthorizationUrlData> result = service.getAuthorizationUrl(tenantId);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isPresent();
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
        // State without the "." separator — no HMAC signature present
        String badState = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("not-a-uuid".getBytes(StandardCharsets.UTF_8));

        Result<Void> result = service.handleCallback("some-code", badState);

        assertThat(result.isFailure()).isTrue();
    }

    @Test
    @DisplayName("handleCallback should reject state with tampered payload")
    void handleCallbackShouldRejectTamperedPayload() {
        Result<GoogleOAuthService.AuthorizationUrlData> urlResult = service.getAuthorizationUrl(tenantId);
        String state = urlResult.getValue().orElseThrow().state();

        String decoded = new String(Base64.getUrlDecoder().decode(state), StandardCharsets.UTF_8);
        int dotIdx = decoded.lastIndexOf('.');
        String payload = decoded.substring(0, dotIdx);
        String sig = decoded.substring(dotIdx + 1);

        // Flip the first character of the payload
        String tamperedPayload = "X" + payload.substring(1);
        String tamperedState = Base64.getUrlEncoder().withoutPadding()
                .encodeToString((tamperedPayload + "." + sig).getBytes(StandardCharsets.UTF_8));

        Result<Void> result = service.handleCallback("some-code", tamperedState);

        assertThat(result.isFailure()).isTrue();
    }

    @Test
    @DisplayName("handleCallback should reject state with tampered signature")
    void handleCallbackShouldRejectTamperedSignature() {
        Result<GoogleOAuthService.AuthorizationUrlData> urlResult = service.getAuthorizationUrl(tenantId);
        String state = urlResult.getValue().orElseThrow().state();

        String decoded = new String(Base64.getUrlDecoder().decode(state), StandardCharsets.UTF_8);
        int dotIdx = decoded.lastIndexOf('.');
        String payload = decoded.substring(0, dotIdx);
        String sig = decoded.substring(dotIdx + 1);

        // Flip the last character of the hex signature
        char lastChar = sig.charAt(sig.length() - 1);
        char flipped = (lastChar == 'a') ? 'b' : 'a';
        String tamperedSig = sig.substring(0, sig.length() - 1) + flipped;
        String tamperedState = Base64.getUrlEncoder().withoutPadding()
                .encodeToString((payload + "." + tamperedSig).getBytes(StandardCharsets.UTF_8));

        Result<Void> result = service.handleCallback("some-code", tamperedState);

        assertThat(result.isFailure()).isTrue();
    }

    @Test
    @DisplayName("handleCallback should reject legacy state without HMAC signature")
    void handleCallbackShouldRejectLegacyStateWithoutSignature() {
        // Old-style state: Base64(tenantId:uuid) — no "." separator, no signature
        String legacyState = Base64.getUrlEncoder().withoutPadding()
                .encodeToString((tenantId.value().toString() + ":" + UUID.randomUUID())
                        .getBytes(StandardCharsets.UTF_8));

        Result<Void> result = service.handleCallback("some-code", legacyState);

        assertThat(result.isFailure()).isTrue();
    }
}
