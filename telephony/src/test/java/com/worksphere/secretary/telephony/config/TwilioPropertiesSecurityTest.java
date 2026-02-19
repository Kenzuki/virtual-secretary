package com.worksphere.secretary.telephony.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests for the security-hardening changes in {@link TwilioProperties}.
 * <p>
 * Verifies that stream token validation cannot be enabled with a blank/null secret,
 * and that the null-mediaStreaming default no longer hardcodes insecure placeholder values.
 */
@DisplayName("TwilioProperties - Security Validation Tests")
class TwilioPropertiesSecurityTest {

    private static final String VALID_SID    = "ACtest000000000000000000000000000000";
    private static final String VALID_TOKEN  = "auth_token_placeholder";
    private static final String VALID_PHONE  = "+48123456789";
    private static final String VALID_URL    = "https://example.com";

    // -------------------------------------------------------------------------
    // MediaStreaming compact constructor
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("MediaStreaming throws when validation enabled and secret is null")
    void mediaStreaming_throwsWhenValidationEnabledAndSecretIsNull() {
        assertThatThrownBy(() ->
                new TwilioProperties.MediaStreaming(true, 1000, 20, true, null, 300))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("stream-token-secret must be configured");
    }

    @Test
    @DisplayName("MediaStreaming throws when validation enabled and secret is blank")
    void mediaStreaming_throwsWhenValidationEnabledAndSecretIsBlank() {
        assertThatThrownBy(() ->
                new TwilioProperties.MediaStreaming(true, 1000, 20, true, "   ", 300))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("stream-token-secret must be configured");
    }

    @Test
    @DisplayName("MediaStreaming allows null secret when validation is disabled")
    void mediaStreaming_allowsNullSecretWhenValidationDisabled() {
        TwilioProperties.MediaStreaming ms =
                new TwilioProperties.MediaStreaming(true, 1000, 20, false, null, 300);
        assertThat(ms.streamTokenSecret()).isNull();
        assertThat(ms.enableStreamTokenValidation()).isFalse();
    }

    @Test
    @DisplayName("MediaStreaming accepts a valid secret when validation is enabled")
    void mediaStreaming_acceptsValidSecretWithValidationEnabled() {
        TwilioProperties.MediaStreaming ms =
                new TwilioProperties.MediaStreaming(true, 1000, 20, true, "my-secure-secret-value", 300);
        assertThat(ms.streamTokenSecret()).isEqualTo("my-secure-secret-value");
    }

    // -------------------------------------------------------------------------
    // Outer constructor - null mediaStreaming default
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("TwilioProperties builds successfully when mediaStreaming is null (defaults to validation-disabled)")
    void twilioProperties_nullMediaStreamingDefaultsToValidationDisabled() {
        TwilioProperties props = new TwilioProperties(
                VALID_SID, VALID_TOKEN, VALID_PHONE, VALID_URL,
                false, null, null);

        assertThat(props.mediaStreaming()).isNotNull();
        assertThat(props.mediaStreaming().enableStreamTokenValidation()).isFalse();
        assertThat(props.mediaStreaming().streamTokenSecret()).isNull();
    }

    @Test
    @DisplayName("TwilioProperties default for null mediaStreaming does not contain 'changeme'")
    void twilioProperties_nullMediaStreamingDefaultHasNoChangemePlaceholder() {
        TwilioProperties props = new TwilioProperties(
                VALID_SID, VALID_TOKEN, VALID_PHONE, VALID_URL,
                false, null, null);

        String secret = props.mediaStreaming().streamTokenSecret();
        // secret may be null (validation disabled), but must NEVER be a "changeme" placeholder
        if (secret != null) {
            assertThat(secret.toLowerCase()).doesNotContain("changeme");
        }
    }
}
