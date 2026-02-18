package com.worksphere.secretary.conversation.domain.model;

import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.regex.Pattern;

/**
 * Value object representing a caller's identifier.
 * <p>
 * Supports multiple identifier formats:
 * <li>E.164 phone numbers: +48123456789</li>
 * <li>Twilio Client: client:username</li>
 * <li>SIP addresses: sip:user@domain.com (future support)</li>
 * <p>
 * The type is automatically detected from the format, or can be explicitly specified.
 */
public record CallerId(String identifier, CallerIdType type) {

    private static final Logger logger = LoggerFactory.getLogger(CallerId.class);

    private static final Pattern E164_PATTERN = Pattern.compile("^\\+[1-9]\\d{1,14}$");
    private static final Pattern CLIENT_PATTERN = Pattern.compile("^client:[a-zA-Z0-9_-]{1,64}$");
    private static final Pattern SIP_PATTERN = Pattern.compile("^sip:[^@]+@[^@]+$");

    /**
     * Compact constructor with format validation.
     */
    public CallerId {
        if (identifier == null || identifier.isBlank()) {
            throw new IllegalArgumentException("Identifier cannot be null or blank");
        }

        // Validate format matches declared type
        switch (type) {
            case PHONE_NUMBER -> {
                if (!E164_PATTERN.matcher(identifier).matches()) {
                    throw new IllegalArgumentException(
                        "Phone number must be in E.164 format (e.g., +48123456789): " + identifier
                    );
                }
            }
            case CLIENT -> {
                if (!CLIENT_PATTERN.matcher(identifier).matches()) {
                    throw new IllegalArgumentException(
                        "Client identifier must match 'client:username' format: " + identifier
                    );
                }
            }
            case SIP -> {
                if (!SIP_PATTERN.matcher(identifier).matches()) {
                    throw new IllegalArgumentException(
                        "SIP address must match 'sip:user@domain' format: " + identifier
                    );
                }
            }
            case UNKNOWN -> // No validation - accept anything for unknown types
                    logger.warn("Unknown caller identifier format: {}", identifier);
        }
    }

    /**
     * Creates a CallerId with auto-detected type from the identifier format.
     *
     * @param identifier the identifier string
     * @return a new CallerId instance with detected type
     * @throws IllegalArgumentException if the identifier is invalid
     */
    public static CallerId of(String identifier) {
        CallerIdType type = detectType(identifier);
        return new CallerId(identifier, type);
    }

    /**
     * Creates a CallerId with explicit type (strict validation).
     *
     * @param identifier the identifier string
     * @param type the explicit identifier type
     * @return a new CallerId instance
     * @throws IllegalArgumentException if the identifier doesn't match the specified type's format
     */
    public static CallerId of(String identifier, CallerIdType type) {
        return new CallerId(identifier, type);
    }

    /**
     * Creates a CallerId from a raw phone number by normalizing it to E.164 format.
     *
     * @param rawPhoneNumber the raw phone number (may contain spaces, dashes, etc.)
     * @param defaultCountryCode the default country code (e.g., "48" for Poland)
     * @return a new CallerId instance with PHONE_NUMBER type
     * @throws IllegalArgumentException if normalization fails
     */
    public static CallerId fromRaw(String rawPhoneNumber, String defaultCountryCode) {
        if (rawPhoneNumber == null || rawPhoneNumber.isBlank()) {
            throw new IllegalArgumentException("Raw phone number cannot be null or blank");
        }
        if (defaultCountryCode == null || defaultCountryCode.isBlank()) {
            throw new IllegalArgumentException("Default country code cannot be null or blank");
        }

        // Check if already a valid non-phone format (client:, sip:) - use as-is
        if (rawPhoneNumber.startsWith("client:") && CLIENT_PATTERN.matcher(rawPhoneNumber).matches()) {
            return new CallerId(rawPhoneNumber, CallerIdType.CLIENT);
        }
        if (rawPhoneNumber.startsWith("sip:") && SIP_PATTERN.matcher(rawPhoneNumber).matches()) {
            return new CallerId(rawPhoneNumber, CallerIdType.SIP);
        }

        // If already in E.164 format, use as-is
        if (E164_PATTERN.matcher(rawPhoneNumber).matches()) {
            return new CallerId(rawPhoneNumber, CallerIdType.PHONE_NUMBER);
        }

        // Otherwise, attempt phone number normalization
        String normalized = rawPhoneNumber.replaceAll("[^+\\d]", "");

        if (!normalized.startsWith("+")) {
            // Remove leading 0 if present (common in local numbers)
            if (normalized.startsWith("0")) {
                normalized = normalized.substring(1);
            }
            normalized = "+" + defaultCountryCode + normalized;
        }

        return new CallerId(normalized, CallerIdType.PHONE_NUMBER);
    }

    /**
     * Detects the identifier type from its format.
     *
     * @param identifier the identifier string
     * @return the detected CallerIdType
     */
    private static CallerIdType detectType(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            throw new IllegalArgumentException("Identifier cannot be null or blank");
        }

        if (E164_PATTERN.matcher(identifier).matches()) {
            return CallerIdType.PHONE_NUMBER;
        }
        if (identifier.startsWith("client:") && CLIENT_PATTERN.matcher(identifier).matches()) {
            return CallerIdType.CLIENT;
        }
        if (identifier.startsWith("sip:") && SIP_PATTERN.matcher(identifier).matches()) {
            return CallerIdType.SIP;
        }

        // Reject anything that doesn't match a known format
        // The UNKNOWN type is reserved only for truly unrecognized Twilio formats
        // For user-provided data (conversation slots), we want strict validation
        throw new IllegalArgumentException(
            "Phone number must be in E.164 format (e.g., +48123456789): " + identifier
        );
    }

    /**
     * Checks if this is a phone number identifier.
     */
    public boolean isPhoneNumber() {
        return type == CallerIdType.PHONE_NUMBER;
    }

    /**
     * Checks if this is a Twilio Client identifier.
     */
    public boolean isClient() {
        return type == CallerIdType.CLIENT;
    }

    /**
     * Checks if this is a SIP address.
     */
    public boolean isSip() {
        return type == CallerIdType.SIP;
    }

    /**
     * Returns a privacy-safe masked representation of this identifier for logging.
     * Phone numbers show only the last 4 digits. Client and SIP identifiers mask the user part.
     */
    public String masked() {
        return switch (type) {
            case PHONE_NUMBER -> identifier.length() > 4
                    ? "***" + identifier.substring(identifier.length() - 4)
                    : "***";
            case CLIENT -> "client:***";
            case SIP -> "sip:***@" + identifier.substring(identifier.indexOf('@') + 1);
            case UNKNOWN -> "***";
        };
    }

    /**
     * Legacy compatibility method - returns the identifier string.
     * @deprecated Use {@link #identifier()} instead
     */
    @Deprecated(forRemoval = true)
    public String phoneNumber() {
        return identifier;
    }

    @Override
    public @NonNull String toString() {
        return identifier;
    }

    /**
     * Identifier type enumeration.
     */
    public enum CallerIdType {
        /** E.164 phone number: +48123456789 */
        PHONE_NUMBER,

        /** Twilio Client identifier: client:username */
        CLIENT,

        /** SIP address: sip:user@domain.com */
        SIP,

        /** Unknown format (fallback) */
        UNKNOWN
    }
}
