package com.worksphere.secretary.telephony.infrastructure.security;

import com.worksphere.secretary.telephony.config.TwilioProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class RecordingTokenServiceTest {

    // 32 characters — minimum for HMAC-SHA256
    private static final String TEST_AUTH_TOKEN = "test-auth-token-is-32-chars-0000";

    private RecordingTokenService tokenService;
    private UUID callId;
    private UUID tenantId;
    private String recordingSid;

    @BeforeEach
    void setUp() {
        TwilioProperties props = new TwilioProperties(
                "test-account-sid",
                TEST_AUTH_TOKEN,
                "+1234567890",
                "https://webhook.example.com",
                false,
                new TwilioProperties.Recording(true, 3600, 3600),
                new TwilioProperties.MediaStreaming(true, 1000, 20, false, "unused-stream-secret-000", 300)
        );
        tokenService = new RecordingTokenService(props);

        callId = UUID.randomUUID();
        tenantId = UUID.randomUUID();
        recordingSid = "RE12345678901234567890123456789012";
    }

    @Test
    void generateAndValidate_roundTrip_returnsExpectedClaims() {
        // When
        String token = tokenService.generateToken(callId, tenantId, recordingSid);
        Claims claims = tokenService.validateAndExtract(token);

        // Then — all embedded values round-trip correctly
        assertThat(claims.getSubject()).isEqualTo(callId.toString());
        assertThat(claims.get("cid", String.class)).isEqualTo(callId.toString());
        assertThat(claims.get("tid", String.class)).isEqualTo(tenantId.toString());
        assertThat(claims.get("rid", String.class)).isEqualTo(recordingSid);
        assertThat(claims.getExpiration()).isAfter(new Date());
    }

    @Test
    void validateAndExtract_expiredToken_throwsRecordingTokenException() {
        // Build a token that expired 1 hour ago using the same key
        SecretKey key = Keys.hmacShaKeyFor(TEST_AUTH_TOKEN.getBytes(StandardCharsets.UTF_8));
        long twoHoursAgo = System.currentTimeMillis() - 7_200_000L;
        String expiredToken = Jwts.builder()
                .subject(callId.toString())
                .claim("cid", callId.toString())
                .claim("tid", tenantId.toString())
                .claim("rid", recordingSid)
                .issuedAt(new Date(twoHoursAgo))
                .expiration(new Date(twoHoursAgo + 3_600_000L)) // expired 1 hour ago
                .signWith(key)
                .compact();

        assertThatThrownBy(() -> tokenService.validateAndExtract(expiredToken))
                .isInstanceOf(RecordingTokenException.class)
                .hasMessageContaining("Invalid or expired recording token");
    }

    @Test
    void validateAndExtract_tamperedSignature_throwsRecordingTokenException() {
        String validToken = tokenService.generateToken(callId, tenantId, recordingSid);

        // Corrupt the signature segment (last part after the second dot)
        int lastDot = validToken.lastIndexOf('.');
        String tamperedToken = validToken.substring(0, lastDot + 1) + "invalidsignature";

        assertThatThrownBy(() -> tokenService.validateAndExtract(tamperedToken))
                .isInstanceOf(RecordingTokenException.class)
                .hasMessageContaining("Invalid or expired recording token");
    }

    @Test
    void validateAndExtract_nullToken_throwsRecordingTokenException() {
        assertThatThrownBy(() -> tokenService.validateAndExtract(null))
                .isInstanceOf(RecordingTokenException.class)
                .hasMessageContaining("missing");
    }

    @Test
    void validateAndExtract_blankToken_throwsRecordingTokenException() {
        assertThatThrownBy(() -> tokenService.validateAndExtract("  "))
                .isInstanceOf(RecordingTokenException.class)
                .hasMessageContaining("missing");
    }

    @Test
    void validateAndExtract_tokenSignedWithDifferentKey_throwsRecordingTokenException() {
        // Token signed with a different secret
        SecretKey wrongKey = Keys.hmacShaKeyFor(
                "completely-different-secret-key-x".getBytes(StandardCharsets.UTF_8));
        String foreignToken = Jwts.builder()
                .subject(callId.toString())
                .claim("cid", callId.toString())
                .claim("tid", tenantId.toString())
                .claim("rid", recordingSid)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3_600_000L))
                .signWith(wrongKey)
                .compact();

        assertThatThrownBy(() -> tokenService.validateAndExtract(foreignToken))
                .isInstanceOf(RecordingTokenException.class)
                .hasMessageContaining("Invalid or expired recording token");
    }
}
