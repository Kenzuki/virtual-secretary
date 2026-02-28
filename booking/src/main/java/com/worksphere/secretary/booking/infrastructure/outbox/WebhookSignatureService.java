package com.worksphere.secretary.booking.infrastructure.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

/**
 * Signs outgoing webhook payloads with HMAC-SHA256.
 *
 * <p>Produces an {@code X-Hub-Signature-256} header value in the form
 * {@code sha256=<64-hex-chars>}, compatible with the GitHub webhook signature format.
 *
 * <p>Signing key priority:
 * <ol>
 *   <li>Per-tenant secret (raw UTF-8 bytes) — strongest isolation.</li>
 *   <li>Global {@code WEBHOOK_SIGNING_SECRET} env var (Base64-encoded 32-byte key).</li>
 *   <li>Built-in dev fallback key — only allowed when the {@code dev} or {@code test} profile is active.</li>
 * </ol>
 */
@Component
public class WebhookSignatureService {

    private static final Logger logger = LoggerFactory.getLogger(WebhookSignatureService.class);
    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final String DEV_FALLBACK_KEY_B64 = "ZGV2LW9ubHkta2V5LW5vdC1mb3ItcHJvZHVjdGlvbiE=";

    private final byte[] globalKeyBytes;

    public WebhookSignatureService() {
        this.globalKeyBytes = resolveGlobalKey();
    }

    /** Package-private constructor for unit tests — bypasses env-var resolution. */
    WebhookSignatureService(byte[] globalKeyBytes) {
        this.globalKeyBytes = globalKeyBytes;
    }

    private static byte[] resolveGlobalKey() {
        String envKey = System.getenv("WEBHOOK_SIGNING_SECRET");
        if (envKey != null && !envKey.isBlank()) {
            return Base64.getDecoder().decode(envKey);
        }

        if (!isDevOrTestProfile()) {
            throw new IllegalStateException(
                    "WEBHOOK_SIGNING_SECRET environment variable is not set. " +
                    "This is required in all non-development environments. " +
                    "Generate a key with: openssl rand -base64 32");
        }

        logger.warn("WEBHOOK_SIGNING_SECRET is not set — using built-in dev key. NEVER use in production!");
        return Base64.getDecoder().decode(DEV_FALLBACK_KEY_B64);
    }

    private static boolean isDevOrTestProfile() {
        String profiles = System.getProperty("spring.profiles.active");
        if (profiles == null || profiles.isBlank()) {
            profiles = System.getenv("SPRING_PROFILES_ACTIVE");
        }
        if (profiles == null || profiles.isBlank()) {
            return false;
        }
        return java.util.Arrays.stream(profiles.split(","))
                .map(String::trim)
                .anyMatch(p -> p.equals("dev") || p.equals("test") || p.equals("e2e"));
    }

    /**
     * Computes the HMAC-SHA256 signature of the given JSON body.
     *
     * @param jsonBody     serialized JSON payload (must match bytes sent over the wire)
     * @param tenantSecret per-tenant signing secret; when present it takes priority over the global key
     * @return {@code "sha256=<64-hex-chars>"}
     */
    public String sign(String jsonBody, Optional<String> tenantSecret) {
        byte[] keyBytes = tenantSecret
                .map(s -> s.getBytes(StandardCharsets.UTF_8))
                .orElse(globalKeyBytes);
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(keyBytes, HMAC_ALGORITHM));
            byte[] digest = mac.doFinal(jsonBody.getBytes(StandardCharsets.UTF_8));
            return "sha256=" + HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to compute webhook signature", e);
        }
    }
}
