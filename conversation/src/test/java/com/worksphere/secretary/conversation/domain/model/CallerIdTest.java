package com.worksphere.secretary.conversation.domain.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CallerIdTest {

    @Test
    void shouldCreateCallerIdWithValidE164Format() {
        CallerId callerId = CallerId.of("+48123456789");
        assertThat(callerId.phoneNumber()).isEqualTo("+48123456789");
    }

    @Test
    void shouldAcceptVariousValidE164Formats() {
        assertThat(CallerId.of("+1234567890")).isNotNull();
        assertThat(CallerId.of("+48123456789")).isNotNull();
        assertThat(CallerId.of("+441234567890")).isNotNull();
        assertThat(CallerId.of("+123456789012345")).isNotNull(); // Max 15 digits
    }

    @Test
    void shouldRejectNullPhoneNumber() {
        assertThatThrownBy(() -> CallerId.of(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cannot be null or blank");
    }

    @Test
    void shouldRejectBlankPhoneNumber() {
        assertThatThrownBy(() -> CallerId.of(""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cannot be null or blank");

        assertThatThrownBy(() -> CallerId.of("   "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cannot be null or blank");
    }

    @Test
    void shouldRejectPhoneNumberWithoutPlusSign() {
        assertThatThrownBy(() -> CallerId.of("48123456789"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must be in E.164 format");
    }

    @Test
    void shouldRejectPhoneNumberStartingWithZero() {
        assertThatThrownBy(() -> CallerId.of("+0123456789"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must be in E.164 format");
    }

    @Test
    void shouldRejectPhoneNumberWithSpaces() {
        assertThatThrownBy(() -> CallerId.of("+48 123 456 789"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must be in E.164 format");
    }

    @Test
    void shouldRejectPhoneNumberWithDashes() {
        assertThatThrownBy(() -> CallerId.of("+48-123-456-789"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must be in E.164 format");
    }

    @Test
    void shouldRejectTooShortPhoneNumber() {
        assertThatThrownBy(() -> CallerId.of("+1"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must be in E.164 format");
    }

    @Test
    void shouldRejectTooLongPhoneNumber() {
        assertThatThrownBy(() -> CallerId.of("+1234567890123456")) // 16 digits
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must be in E.164 format");
    }

    @Test
    void shouldNormalizeRawPhoneNumberWithDefaultCountryCode() {
        CallerId callerId = CallerId.fromRaw("123456789", "48");
        assertThat(callerId.phoneNumber()).isEqualTo("+48123456789");
    }

    @Test
    void shouldNormalizeRawPhoneNumberWithLeadingZero() {
        CallerId callerId = CallerId.fromRaw("0123456789", "48");
        assertThat(callerId.phoneNumber()).isEqualTo("+48123456789");
    }

    @Test
    void shouldNormalizeRawPhoneNumberWithSpaces() {
        CallerId callerId = CallerId.fromRaw("123 456 789", "48");
        assertThat(callerId.phoneNumber()).isEqualTo("+48123456789");
    }

    @Test
    void shouldNormalizeRawPhoneNumberWithDashes() {
        CallerId callerId = CallerId.fromRaw("123-456-789", "48");
        assertThat(callerId.phoneNumber()).isEqualTo("+48123456789");
    }

    @Test
    void shouldNotModifyAlreadyFormattedE164Number() {
        CallerId callerId = CallerId.fromRaw("+48123456789", "1");
        assertThat(callerId.phoneNumber()).isEqualTo("+48123456789");
    }

    @Test
    void shouldRejectNullRawPhoneNumber() {
        assertThatThrownBy(() -> CallerId.fromRaw(null, "48"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Raw phone number cannot be null or blank");
    }

    @Test
    void shouldRejectNullCountryCode() {
        assertThatThrownBy(() -> CallerId.fromRaw("123456789", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Default country code cannot be null or blank");
    }

    @Test
    void shouldProduceCorrectStringRepresentation() {
        CallerId callerId = CallerId.of("+48123456789");
        assertThat(callerId.toString()).isEqualTo("+48123456789");
    }
}
