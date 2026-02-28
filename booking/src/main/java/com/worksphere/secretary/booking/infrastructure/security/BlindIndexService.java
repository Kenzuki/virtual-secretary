package com.worksphere.secretary.booking.infrastructure.security;

import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Computes deterministic HMAC-SHA256 blind indexes for searchable PII fields.
 *
 * <p>Because AES-GCM uses a random IV, the same plaintext produces different ciphertext
 * on every encryption — preventing direct equality lookups on encrypted columns.
 * A blind index is a deterministic, one-way hash of the plaintext that can be stored
 * alongside the encrypted column and used in {@code WHERE ... = :hash} queries.
 *
 * <p>The HMAC key is the same {@code PAYLOAD_ENCRYPTION_KEY} env var used by
 * {@link EncryptedStringConverter}. No additional secrets are required.
 */
@Component
public class BlindIndexService {

    private static final String DEV_FALLBACK_KEY_B64 = "ZGV2LW9ubHkta2V5LW5vdC1mb3ItcHJvZHVjdGlvbiE=";
    private static final String HMAC_ALGORITHM = "HmacSHA256";

    private final byte[] keyBytes;

    public BlindIndexService() {
        String envKey = System.getenv("PAYLOAD_ENCRYPTION_KEY");
        String base64Key = (envKey != null && !envKey.isBlank()) ? envKey : DEV_FALLBACK_KEY_B64;
        this.keyBytes = Base64.getDecoder().decode(base64Key);
        if (this.keyBytes.length != 32) {
            throw new IllegalStateException(
                    "PAYLOAD_ENCRYPTION_KEY must decode to exactly 32 bytes (AES-256). Got: " + this.keyBytes.length);
        }
    }

    /**
     * Computes a deterministic HMAC-SHA256 blind index for the given plaintext value.
     *
     * @param value the plaintext to index
     * @return 64-character lowercase hex digest, or {@code null} if input is {@code null}
     */
    public String compute(String value) {
        if (value == null) {
            return null;
        }
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(keyBytes, HMAC_ALGORITHM));
            byte[] digest = mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to compute blind index", e);
        }
    }
}
