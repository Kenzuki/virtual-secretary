package com.worksphere.secretary.conversation.domain.model;

import org.jspecify.annotations.NonNull;

import java.util.regex.Pattern;

/**
 * Value object representing a caller's phone number in E.164 format.
 * E.164 format: +[country code][subscriber number]
 * Example: +48123456789
 */
public record CallerId(String phoneNumber) {

    private static final Pattern E164_PATTERN = Pattern.compile("^\\+[1-9]\\d{1,14}$");

    /**
     * Compact constructor with validation.
     */
    public CallerId {
        if (phoneNumber == null || phoneNumber.isBlank()) {
            throw new IllegalArgumentException("Phone number cannot be null or blank");
        }
        if (!E164_PATTERN.matcher(phoneNumber).matches()) {
            throw new IllegalArgumentException(
                "Phone number must be in E.164 format (e.g., +48123456789): " + phoneNumber
            );
        }
    }

    /**
     * Creates a CallerId from an E.164 formatted phone number.
     *
     * @param phoneNumber the phone number in E.164 format
     * @return a new CallerId instance
     * @throws IllegalArgumentException if the phone number is not in valid E.164 format
     */
    public static CallerId of(String phoneNumber) {
        return new CallerId(phoneNumber);
    }

    /**
     * Creates a CallerId from a raw phone number by normalizing it to E.164 format.
     * This method assumes the country code if not present.
     *
     * @param rawPhoneNumber the raw phone number (may contain spaces, dashes, etc.)
     * @param defaultCountryCode the default country code to use (e.g., "48" for Poland)
     * @return a new CallerId instance
     * @throws IllegalArgumentException if normalization fails or result is invalid
     */
    public static CallerId fromRaw(String rawPhoneNumber, String defaultCountryCode) {
        if (rawPhoneNumber == null || rawPhoneNumber.isBlank()) {
            throw new IllegalArgumentException("Raw phone number cannot be null or blank");
        }
        if (defaultCountryCode == null || defaultCountryCode.isBlank()) {
            throw new IllegalArgumentException("Default country code cannot be null or blank");
        }

        // Remove all non-digit characters except leading +
        String normalized = rawPhoneNumber.replaceAll("[^+\\d]", "");

        // If doesn't start with +, prepend default country code
        if (!normalized.startsWith("+")) {
            // Remove leading 0 if present (common in local numbers)
            if (normalized.startsWith("0")) {
                normalized = normalized.substring(1);
            }
            normalized = "+" + defaultCountryCode + normalized;
        }

        return new CallerId(normalized);
    }

    @Override
    public @NonNull String toString() {
        return phoneNumber;
    }
}
