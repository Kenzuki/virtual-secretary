package com.worksphere.secretary.telephony.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.event.ApplicationReadyEvent;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link CredentialSecurityValidator}.
 * <p>
 * Verifies that placeholder "changeme" values are rejected at startup and that
 * real credential values pass validation without error.
 */
@DisplayName("CredentialSecurityValidator - Startup Credential Checks")
class CredentialSecurityValidatorTest {

    private static final String VALID_SID    = "ACtest000000000000000000000000000000";
    private static final String VALID_TOKEN  = "a1b2c3d4e5f6real_token_placeholder";
    private static final String VALID_PHONE  = "+48123456789";
    private static final String VALID_URL    = "https://prod.example.com";
    private static final String VALID_SECRET = "super-secure-stream-secret-value";

    private ApplicationReadyEvent readyEvent;

    @BeforeEach
    void setUp() {
        readyEvent = mock(ApplicationReadyEvent.class);
    }

    private TwilioProperties buildTwilioProps(String accountSid, String authToken, String streamSecret) {
        TwilioProperties.MediaStreaming ms = (streamSecret != null && !streamSecret.isBlank())
                ? new TwilioProperties.MediaStreaming(true, 1000, 20, true, streamSecret, 300)
                : new TwilioProperties.MediaStreaming(true, 1000, 20, false, null, 300);
        return new TwilioProperties(accountSid, authToken, VALID_PHONE, VALID_URL, true,
                new TwilioProperties.Recording(true, 3600, 3600), ms);
    }

    // -------------------------------------------------------------------------
    // Passing cases
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("Valid credentials pass without exception")
    void validCredentials_noExceptionThrown() {
        TwilioProperties twilio = buildTwilioProps(VALID_SID, VALID_TOKEN, VALID_SECRET);
        CredentialSecurityValidator validator = new CredentialSecurityValidator(twilio, null, null);

        assertThatCode(() -> validator.onApplicationEvent(readyEvent))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Null optional properties (Deepgram/ElevenLabs absent) do not cause NPE")
    void nullOptionalProperties_noNpe() {
        TwilioProperties twilio = buildTwilioProps(VALID_SID, VALID_TOKEN, VALID_SECRET);
        CredentialSecurityValidator validator = new CredentialSecurityValidator(twilio, null, null);

        assertThatCode(() -> validator.onApplicationEvent(readyEvent))
                .doesNotThrowAnyException();
    }

    // -------------------------------------------------------------------------
    // Failing cases - "changeme" in Twilio credentials
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("'changeme' in account-sid triggers IllegalStateException")
    void changemeInAccountSid_throwsIllegalStateException() {
        TwilioProperties twilio = buildTwilioProps("changeme", VALID_TOKEN, VALID_SECRET);
        CredentialSecurityValidator validator = new CredentialSecurityValidator(twilio, null, null);

        assertThatThrownBy(() -> validator.onApplicationEvent(readyEvent))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("telephony.twilio.account-sid");
    }

    @Test
    @DisplayName("'changeme' in auth-token triggers IllegalStateException")
    void changemeInAuthToken_throwsIllegalStateException() {
        TwilioProperties twilio = buildTwilioProps(VALID_SID, "changeme", VALID_SECRET);
        CredentialSecurityValidator validator = new CredentialSecurityValidator(twilio, null, null);

        assertThatThrownBy(() -> validator.onApplicationEvent(readyEvent))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("telephony.twilio.auth-token");
    }

    @Test
    @DisplayName("'changeme' in stream-token-secret triggers IllegalStateException")
    void changemeInStreamTokenSecret_throwsIllegalStateException() {
        // Build props manually: we need changeme in the secret but still passing the constructor
        // (constructor throws only when blank, not when it contains "changeme")
        TwilioProperties.MediaStreaming ms = new TwilioProperties.MediaStreaming(
                true, 1000, 20, true, "changeme-secret", 300);
        TwilioProperties twilio = new TwilioProperties(VALID_SID, VALID_TOKEN, VALID_PHONE, VALID_URL,
                true, new TwilioProperties.Recording(true, 3600, 3600), ms);

        CredentialSecurityValidator validator = new CredentialSecurityValidator(twilio, null, null);

        assertThatThrownBy(() -> validator.onApplicationEvent(readyEvent))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("telephony.twilio.media-streaming.stream-token-secret");
    }

    @Test
    @DisplayName("Multiple 'changeme' violations are all listed in the exception message")
    void multipleViolations_allListedInMessage() {
        TwilioProperties twilio = buildTwilioProps("changeme-sid", "changeme-token", VALID_SECRET);
        CredentialSecurityValidator validator = new CredentialSecurityValidator(twilio, null, null);

        assertThatThrownBy(() -> validator.onApplicationEvent(readyEvent))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("telephony.twilio.account-sid")
                .hasMessageContaining("telephony.twilio.auth-token");
    }

    // -------------------------------------------------------------------------
    // Case-insensitive check
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("'CHANGEME' (uppercase) is also rejected")
    void uppercaseChangeme_isRejected() {
        TwilioProperties twilio = buildTwilioProps(VALID_SID, "CHANGEME", VALID_SECRET);
        CredentialSecurityValidator validator = new CredentialSecurityValidator(twilio, null, null);

        assertThatThrownBy(() -> validator.onApplicationEvent(readyEvent))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("telephony.twilio.auth-token");
    }
}
