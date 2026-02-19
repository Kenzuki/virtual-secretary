package com.worksphere.secretary.telephony.infrastructure.security;

import com.worksphere.secretary.telephony.config.TwilioProperties;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * Generates and validates short-lived JWT tokens for WebSocket media stream authentication.
 * <p>
 * A token is embedded in the TwiML {@code <Stream>} {@code <Parameter>} element.
 * Twilio forwards it in the {@code start} event's {@code customParameters}.
 * The WebSocket handler validates the token before accepting the stream.
 */
@Component
public class MediaStreamTokenService {

    private static final Logger logger = LoggerFactory.getLogger(MediaStreamTokenService.class);

    private final TwilioProperties twilioProperties;

    public MediaStreamTokenService(TwilioProperties twilioProperties) {
        this.twilioProperties = twilioProperties;
    }

    /**
     * Generates a short-lived JWT with the given callSid as the subject.
     *
     * @param callSid Twilio call SID to embed as the token subject
     * @return signed JWT string
     */
    public String generateStreamToken(String callSid) {
        TwilioProperties.MediaStreaming config = twilioProperties.mediaStreaming();
        SecretKey key = buildKey(config.streamTokenSecret());

        long now = System.currentTimeMillis();
        long ttlMs = (long) config.streamTokenTtlSeconds() * 1000;

        String token = Jwts.builder()
                .subject(callSid)
                .issuedAt(new Date(now))
                .expiration(new Date(now + ttlMs))
                .signWith(key)
                .compact();

        logger.debug("Generated stream token for callSid={}", callSid);
        return token;
    }

    /**
     * Validates a stream token.
     * <p>
     * Returns {@code true} when:
     * <ul>
     *   <li>Validation is disabled via configuration, OR</li>
     *   <li>The token is valid, not expired, and its subject matches {@code callSid}</li>
     * </ul>
     *
     * @param token   JWT token from {@code customParameters}
     * @param callSid expected Twilio call SID
     * @return true if the token is acceptable, false otherwise
     */
    public boolean validateStreamToken(String token, String callSid) {
        TwilioProperties.MediaStreaming config = twilioProperties.mediaStreaming();

        if (!config.enableStreamTokenValidation()) {
            logger.debug("Stream token validation is disabled");
            return true;
        }

        if (token == null || token.isBlank()) {
            logger.warn("Rejected stream: missing token for callSid={}", callSid);
            return false;
        }

        try {
            SecretKey key = buildKey(config.streamTokenSecret());
            String subject = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload()
                    .getSubject();

            if (!callSid.equals(subject)) {
                logger.warn("Rejected stream: token subject '{}' does not match callSid='{}'", subject, callSid);
                return false;
            }

            logger.debug("Stream token validated for callSid={}", callSid);
            return true;

        } catch (JwtException e) {
            logger.warn("Rejected stream: invalid token for callSid={} — {}", callSid, e.getMessage());
            return false;
        }
    }

    private SecretKey buildKey(String secret) {
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        // Keys.hmacShaKeyFor pads/truncates to the correct HMAC-SHA256 key length
        return Keys.hmacShaKeyFor(keyBytes);
    }
}
