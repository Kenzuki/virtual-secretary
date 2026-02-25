package com.worksphere.secretary.telephony.infrastructure.security;

import com.worksphere.secretary.telephony.config.TwilioProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

/**
 * Generates and validates short-lived JWT tokens for time-limited recording downloads.
 * <p>
 * The token is embedded in the proxy URL returned by {@code getRecordingUrl()}.
 * The download endpoint validates the token before proxying the audio from Twilio.
 * <p>
 * Claims layout:
 * <ul>
 *   <li>{@code sub} / {@code cid} — call UUID</li>
 *   <li>{@code tid} — tenant UUID</li>
 *   <li>{@code rid} — Twilio Recording SID (e.g. {@code RE...})</li>
 * </ul>
 * Signing key: {@code twilioProperties.authToken()} (HMAC-SHA256).
 * TTL: 1 hour.
 */
@Component
public class RecordingTokenService {

    private static final Logger logger = LoggerFactory.getLogger(RecordingTokenService.class);

    /** Token time-to-live: 1 hour. */
    private static final long TTL_MS = 60L * 60 * 1000;

    private final TwilioProperties twilioProperties;

    public RecordingTokenService(TwilioProperties twilioProperties) {
        this.twilioProperties = twilioProperties;
    }

    /**
     * Generates a signed, time-limited JWT for the given recording.
     *
     * @param callId      the call UUID (embedded as {@code sub} and {@code cid})
     * @param tenantId    the tenant UUID (embedded as {@code tid})
     * @param recordingSid the Twilio Recording SID (embedded as {@code rid})
     * @return compact JWT string
     */
    public String generateToken(UUID callId, UUID tenantId, String recordingSid) {
        SecretKey key = buildKey();
        long now = System.currentTimeMillis();

        String token = Jwts.builder()
                .subject(callId.toString())
                .claim("cid", callId.toString())
                .claim("tid", tenantId.toString())
                .claim("rid", recordingSid)
                .issuedAt(new Date(now))
                .expiration(new Date(now + TTL_MS))
                .signWith(key)
                .compact();

        logger.debug("Generated recording token for callId={}", callId);
        return token;
    }

    /**
     * Validates the token and returns its claims.
     *
     * @param token compact JWT string
     * @return parsed {@link Claims} on success
     * @throws RecordingTokenException if the token is null, expired, or has an invalid signature
     */
    public Claims validateAndExtract(String token) {
        if (token == null || token.isBlank()) {
            throw new RecordingTokenException("Recording token is missing");
        }

        try {
            SecretKey key = buildKey();
            return Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (JwtException e) {
            logger.warn("Invalid recording token: {}", e.getMessage());
            throw new RecordingTokenException("Invalid or expired recording token", e);
        }
    }

    private SecretKey buildKey() {
        byte[] keyBytes = twilioProperties.authToken().getBytes(StandardCharsets.UTF_8);
        return Keys.hmacShaKeyFor(keyBytes);
    }
}
