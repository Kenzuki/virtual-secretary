package com.worksphere.secretary.tenant.infrastructure.security;

import com.worksphere.secretary.tenant.domain.CalendarIntegration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EncryptedCalendarIntegrationConverterTest {

    private EncryptedCalendarIntegrationConverter converter;

    @BeforeEach
    void setUp() {
        converter = new EncryptedCalendarIntegrationConverter();
    }

    @Test
    void encryptDecryptRoundtrip_googleCalendar() {
        CalendarIntegration original = CalendarIntegration.googleCalendar(
                "primary@example.com",
                "1//0g_google_refresh_token_example");

        String encrypted = converter.convertToDatabaseColumn(original);
        CalendarIntegration decrypted = converter.convertToEntityAttribute(encrypted);

        assertThat(decrypted).isNotNull();
        assertThat(decrypted.getProvider()).isEqualTo(original.getProvider());
        assertThat(decrypted.getCalendarId()).isEqualTo(original.getCalendarId());
        assertThat(decrypted.getRefreshToken()).isEqualTo(original.getRefreshToken());
        assertThat(decrypted.isEnabled()).isEqualTo(original.isEnabled());
    }

    @Test
    void twoEncryptionsOfSameInput_produceDifferentCiphertexts() {
        CalendarIntegration input = CalendarIntegration.googleCalendar("cal@example.com", "1//0gRefreshToken");

        String first = converter.convertToDatabaseColumn(input);
        String second = converter.convertToDatabaseColumn(input);

        assertThat(first).isNotEqualTo(second);
        // Both must still decrypt to the same value
        CalendarIntegration decryptedFirst = converter.convertToEntityAttribute(first);
        CalendarIntegration decryptedSecond = converter.convertToEntityAttribute(second);
        assertThat(decryptedFirst.getRefreshToken()).isEqualTo(input.getRefreshToken());
        assertThat(decryptedSecond.getRefreshToken()).isEqualTo(input.getRefreshToken());
    }

    @Test
    void nullInput_returnNullInBothDirections() {
        assertThat(converter.convertToDatabaseColumn(null)).isNull();
        assertThat(converter.convertToEntityAttribute(null)).isNull();
    }

    @Test
    void tamperedCiphertext_throwsException() {
        CalendarIntegration original = CalendarIntegration.googleCalendar("cal@example.com", "some_refresh_token");
        String encrypted = converter.convertToDatabaseColumn(original);

        // Corrupt the Base64-encoded ciphertext by flipping bytes in the middle
        byte[] bytes = java.util.Base64.getDecoder().decode(encrypted);
        bytes[bytes.length - 1] ^= (byte) 0xFF; // Flip last byte (GCM authentication tag)
        String tampered = java.util.Base64.getEncoder().encodeToString(bytes);

        assertThatThrownBy(() -> converter.convertToEntityAttribute(tampered))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Failed to decrypt");
    }
}
