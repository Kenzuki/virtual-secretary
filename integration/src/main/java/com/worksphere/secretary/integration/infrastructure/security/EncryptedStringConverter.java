package com.worksphere.secretary.integration.infrastructure.security;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * JPA AttributeConverter that encrypts/decrypts String columns using AES-256-GCM.
 *
 * <p>The encryption key is read from the {@code PAYLOAD_ENCRYPTION_KEY} environment variable.
 * The value must be a Base64-encoded 32-byte (256-bit) key.
 *
 * <p>Format stored in the database: {@code Base64(IV || ciphertext)}
 * where IV is a 12-byte random nonce. GCM authentication tag (16 bytes) is appended by
 * the JVM's AES/GCM implementation and included in the ciphertext bytes.
 *
 * <p><strong>WARNING:</strong> The built-in dev key is hard-coded for local development only.
 * Set {@code PAYLOAD_ENCRYPTION_KEY} in ALL production/staging environments.
 */
@Converter
public class EncryptedStringConverter implements AttributeConverter<String, String> {

    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int IV_LENGTH_BYTES = 12;
    private static final int GCM_TAG_LENGTH_BITS = 128;

    /**
     * Dev-only fallback key (32 bytes). NEVER use in production.
     * "dev-only-key-not-for-production!!" as UTF-8 is 34 chars — padded/truncated to 32 bytes below.
     */
    private static final String DEV_FALLBACK_KEY_B64 = "ZGV2LW9ubHkta2V5LW5vdC1mb3ItcHJvZHVjdGlvbiE=";

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final SecretKey secretKey;

    public EncryptedStringConverter() {
        this.secretKey = resolveKey();
    }

    private static SecretKey resolveKey() {
        String envKey = System.getenv("PAYLOAD_ENCRYPTION_KEY");
        if (envKey != null && !envKey.isBlank()) {
            byte[] keyBytes = Base64.getDecoder().decode(envKey);
            if (keyBytes.length != 32) {
                throw new IllegalStateException(
                        "PAYLOAD_ENCRYPTION_KEY must decode to exactly 32 bytes (AES-256). Got: " + keyBytes.length);
            }
            return new SecretKeySpec(keyBytes, "AES");
        }

        if (!isDevOrTestProfile()) {
            throw new IllegalStateException(
                    "PAYLOAD_ENCRYPTION_KEY environment variable is not set. " +
                    "This is required in all non-development environments. " +
                    "Generate a key with: openssl rand -base64 32");
        }

        java.util.logging.Logger.getLogger(EncryptedStringConverter.class.getName())
                .warning("PAYLOAD_ENCRYPTION_KEY is not set — using built-in dev key. NEVER use in production!");
        byte[] keyBytes = Base64.getDecoder().decode(DEV_FALLBACK_KEY_B64);
        return new SecretKeySpec(keyBytes, "AES");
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

    @Override
    public String convertToDatabaseColumn(String plaintext) {
        if (plaintext == null) {
            return null;
        }
        try {
            byte[] iv = new byte[IV_LENGTH_BYTES];
            SECURE_RANDOM.nextBytes(iv);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, new GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv));
            byte[] ciphertext = cipher.doFinal(plaintext.getBytes(java.nio.charset.StandardCharsets.UTF_8));

            // Prepend IV to ciphertext: [IV (12 bytes) | ciphertext+tag]
            byte[] combined = new byte[IV_LENGTH_BYTES + ciphertext.length];
            System.arraycopy(iv, 0, combined, 0, IV_LENGTH_BYTES);
            System.arraycopy(ciphertext, 0, combined, IV_LENGTH_BYTES, ciphertext.length);

            return Base64.getEncoder().encodeToString(combined);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to encrypt column value", e);
        }
    }

    @Override
    public String convertToEntityAttribute(String dbData) {
        if (dbData == null) {
            return null;
        }
        try {
            byte[] combined = Base64.getDecoder().decode(dbData);

            byte[] iv = new byte[IV_LENGTH_BYTES];
            System.arraycopy(combined, 0, iv, 0, IV_LENGTH_BYTES);

            int ciphertextLength = combined.length - IV_LENGTH_BYTES;
            byte[] ciphertext = new byte[ciphertextLength];
            System.arraycopy(combined, IV_LENGTH_BYTES, ciphertext, 0, ciphertextLength);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.DECRYPT_MODE, secretKey, new GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv));
            byte[] plaintext = cipher.doFinal(ciphertext);

            return new String(plaintext, java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to decrypt column value", e);
        }
    }
}
