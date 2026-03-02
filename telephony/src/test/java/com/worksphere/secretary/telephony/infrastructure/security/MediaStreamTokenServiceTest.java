package com.worksphere.secretary.telephony.infrastructure.security;

import com.worksphere.secretary.telephony.config.TwilioProperties;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;

class MediaStreamTokenServiceTest {

    private static final String TEST_SECRET = "test-secret-that-is-long-enough-for-hmac-sha256";
    private static final String CALL_SID = "CA1234567890abcdef1234567890abcdef";

    private TwilioProperties twilioPropertiesWithValidation;
    private TwilioProperties twilioPropertiesWithoutValidation;

    @BeforeEach
    void setUp() {
        twilioPropertiesWithValidation = buildProperties(true, TEST_SECRET, 300);
        twilioPropertiesWithoutValidation = buildProperties(false, TEST_SECRET, 300);
    }

    @Test
    void generateStreamToken_returnsNonNullParseableJwt() {
        MediaStreamTokenService service = new MediaStreamTokenService(twilioPropertiesWithValidation);

        String token = service.generateStreamToken(CALL_SID);

        assertThat(token).isNotNull().isNotBlank();
        // Validate it can be parsed and subject matches
        SecretKey key = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        String subject = Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload()
                .getSubject();
        assertThat(subject).isEqualTo(CALL_SID);
    }

    @Test
    void validateStreamToken_returnsTrue_forValidTokenAndMatchingCallSid() {
        MediaStreamTokenService service = new MediaStreamTokenService(twilioPropertiesWithValidation);

        String token = service.generateStreamToken(CALL_SID);

        assertThat(service.validateStreamToken(token, CALL_SID)).isTrue();
    }

    @Test
    void validateStreamToken_returnsFalse_forExpiredToken() {
        MediaStreamTokenService service = new MediaStreamTokenService(twilioPropertiesWithValidation);

        // Build a token that is already expired
        SecretKey key = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        long past = System.currentTimeMillis() - 60_000; // 1 minute ago
        String expiredToken = Jwts.builder()
                .subject(CALL_SID)
                .issuedAt(new Date(past - 1000))
                .expiration(new Date(past))
                .signWith(key)
                .compact();

        assertThat(service.validateStreamToken(expiredToken, CALL_SID)).isFalse();
    }

    @Test
    void validateStreamToken_returnsFalse_forWrongCallSid() {
        MediaStreamTokenService service = new MediaStreamTokenService(twilioPropertiesWithValidation);

        String token = service.generateStreamToken(CALL_SID);

        assertThat(service.validateStreamToken(token, "CA-different-call-sid-xxxxxxxxxxxx")).isFalse();
    }

    @Test
    void validateStreamToken_returnsFalse_forNullToken() {
        MediaStreamTokenService service = new MediaStreamTokenService(twilioPropertiesWithValidation);

        assertThat(service.validateStreamToken(null, CALL_SID)).isFalse();
    }

    @Test
    void validateStreamToken_returnsFalse_forBlankToken() {
        MediaStreamTokenService service = new MediaStreamTokenService(twilioPropertiesWithValidation);

        assertThat(service.validateStreamToken("   ", CALL_SID)).isFalse();
    }

    @Test
    void validateStreamToken_returnsTrue_whenValidationIsDisabled() {
        MediaStreamTokenService service = new MediaStreamTokenService(twilioPropertiesWithoutValidation);

        // Even a null token should pass when validation is disabled
        assertThat(service.validateStreamToken(null, CALL_SID)).isTrue();
    }

    // -------------------------------------------------------------------------
    // Helper
    // -------------------------------------------------------------------------

    private TwilioProperties buildProperties(boolean enableValidation, String secret, int ttlSeconds) {
        TwilioProperties.MediaStreaming mediaStreaming = new TwilioProperties.MediaStreaming(
                true,            // enabled
                1000,            // bufferSize
                20,              // audioSendIntervalMs
                enableValidation,
                secret,
                ttlSeconds
        );
        TwilioProperties.Recording recording = new TwilioProperties.Recording(false, 3600, 3600);

        return new TwilioProperties(
                "ACtest000000000000000000000000000000",
                "auth_token_placeholder",
                "+48123456789",
                "https://example.com",
                false,
                recording,
                mediaStreaming
        );
    }
}
