package com.worksphere.secretary.integration.infrastructure.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EncryptedStringConverterTest {

    private EncryptedStringConverter converter;
    private String savedProfile;

    @BeforeEach
    void setUp() {
        savedProfile = System.getProperty("spring.profiles.active");
        System.setProperty("spring.profiles.active", "test");
        converter = new EncryptedStringConverter();
    }

    @AfterEach
    void tearDown() {
        if (savedProfile != null) {
            System.setProperty("spring.profiles.active", savedProfile);
        } else {
            System.clearProperty("spring.profiles.active");
        }
    }

    @Test
    void encryptDecryptRoundtrip_returnsOriginalValue() {
        String original = "ya29.a0AfH6SMBxyz_google_oauth_access_token_example";

        String encrypted = converter.convertToDatabaseColumn(original);
        String decrypted = converter.convertToEntityAttribute(encrypted);

        assertThat(decrypted).isEqualTo(original);
    }

    @Test
    void twoEncryptionsOfSameInput_produceDifferentCiphertexts() {
        String input = "1//0gRefreshTokenExample";

        String first = converter.convertToDatabaseColumn(input);
        String second = converter.convertToDatabaseColumn(input);

        assertThat(first).isNotEqualTo(second);
        // Both must still decrypt to the same value
        assertThat(converter.convertToEntityAttribute(first)).isEqualTo(input);
        assertThat(converter.convertToEntityAttribute(second)).isEqualTo(input);
    }

    @Test
    void nullInput_returnNullInBothDirections() {
        assertThat(converter.convertToDatabaseColumn(null)).isNull();
        assertThat(converter.convertToEntityAttribute(null)).isNull();
    }

    @Test
    void tamperedCiphertext_throwsException() {
        String encrypted = converter.convertToDatabaseColumn("ya29.some_access_token");

        // Corrupt the Base64-encoded ciphertext by flipping bytes in the middle
        byte[] bytes = java.util.Base64.getDecoder().decode(encrypted);
        bytes[bytes.length - 1] ^= (byte) 0xFF; // Flip last byte (GCM authentication tag)
        String tampered = java.util.Base64.getEncoder().encodeToString(bytes);

        assertThatThrownBy(() -> converter.convertToEntityAttribute(tampered))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Failed to decrypt");
    }

    @Test
    void missingKey_withProductionProfile_throwsOnStartup() {
        System.setProperty("spring.profiles.active", "prod");
        assertThatThrownBy(EncryptedStringConverter::new)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("PAYLOAD_ENCRYPTION_KEY");
    }
}
