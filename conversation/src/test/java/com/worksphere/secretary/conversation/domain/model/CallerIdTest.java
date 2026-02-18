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

    @Test
    void shouldCreateCallerIdWithTwilioClientFormat() {
        CallerId callerId = CallerId.of("client:Anonymous");

        assertThat(callerId.identifier()).isEqualTo("client:Anonymous");
        assertThat(callerId.type()).isEqualTo(CallerId.CallerIdType.CLIENT);
        assertThat(callerId.isClient()).isTrue();
        assertThat(callerId.isPhoneNumber()).isFalse();
    }

    @Test
    void shouldCreateCallerIdWithClientUsername() {
        CallerId callerId = CallerId.of("client:john_doe-123");

        assertThat(callerId.identifier()).isEqualTo("client:john_doe-123");
        assertThat(callerId.type()).isEqualTo(CallerId.CallerIdType.CLIENT);
    }

    @Test
    void shouldAutoDetectPhoneNumberType() {
        CallerId callerId = CallerId.of("+48123456789");

        assertThat(callerId.type()).isEqualTo(CallerId.CallerIdType.PHONE_NUMBER);
        assertThat(callerId.isPhoneNumber()).isTrue();
        assertThat(callerId.isClient()).isFalse();
    }

    @Test
    void shouldRejectInvalidClientFormat() {
        assertThatThrownBy(() -> CallerId.of("client:", CallerId.CallerIdType.CLIENT))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Client identifier must match");

        assertThatThrownBy(() -> CallerId.of("client:@invalid", CallerId.CallerIdType.CLIENT))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Client identifier must match");
    }

    @Test
    void shouldSupportSIPAddressFormat() {
        CallerId callerId = CallerId.of("sip:user@domain.com");

        assertThat(callerId.type()).isEqualTo(CallerId.CallerIdType.SIP);
        assertThat(callerId.identifier()).isEqualTo("sip:user@domain.com");
        assertThat(callerId.isSip()).isTrue();
    }

    @Test
    void shouldRejectUnknownFormat() {
        assertThatThrownBy(() -> CallerId.of("some-weird-format"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Phone number must be in E.164 format");
    }

    @Test
    void shouldPreserveBackwardsCompatibilityWithPhoneNumberMethod() {
        CallerId phoneCallerId = CallerId.of("+48123456789");
        assertThat(phoneCallerId.phoneNumber()).isEqualTo("+48123456789");

        CallerId clientCallerId = CallerId.of("client:Anonymous");
        assertThat(clientCallerId.phoneNumber()).isEqualTo("client:Anonymous");
    }

    @Test
    void shouldHandleFromRawWithClientIdentifier() {
        CallerId callerId = CallerId.fromRaw("client:test_user", "48");

        assertThat(callerId.type()).isEqualTo(CallerId.CallerIdType.CLIENT);
        assertThat(callerId.identifier()).isEqualTo("client:test_user");
    }

    @Test
    void maskedShouldShowOnlyLastFourDigitsForPhoneNumber() {
        CallerId callerId = CallerId.of("+48123456789");
        assertThat(callerId.masked()).isEqualTo("***6789");
    }

    @Test
    void maskedShouldReturnThreeStarsForShortPhoneNumber() {
        // A 4-digit number is exactly at the boundary - still returns "***" + last 4
        // A number ≤ 4 chars would need a direct PHONE_NUMBER construction bypassing validation,
        // so we test the ≤4 boundary via the UNKNOWN type
        CallerId callerId = new CallerId("1234", CallerId.CallerIdType.UNKNOWN);
        assertThat(callerId.masked()).isEqualTo("***");
    }

    @Test
    void maskedShouldMaskClientIdentifier() {
        CallerId callerId = CallerId.of("client:john_doe");
        assertThat(callerId.masked()).isEqualTo("client:***");
    }

    @Test
    void maskedShouldMaskSipAddressUserPartOnly() {
        CallerId callerId = CallerId.of("sip:user@domain.com");
        assertThat(callerId.masked()).isEqualTo("sip:***@domain.com");
    }
}
