package com.worksphere.secretary.infrastructure.security;

import org.owasp.encoder.Encode;

/**
 * Utility for protecting against XSS attacks in error responses.
 * Sanitizes user-controlled data before inclusion in API responses.
 */
public final class XssProtectionUtil {

    private XssProtectionUtil() {
        throw new UnsupportedOperationException("Utility class");
    }

    /**
     * Sanitizes a string for safe inclusion in HTML contexts.
     * Handles null values gracefully.
     */
    public static String sanitize(String input) {
        if (input == null) {
            return null;
        }
        return Encode.forHtml(input);
    }

    /**
     * Sanitizes an object's string representation.
     * Handles null values and toString() exceptions.
     */
    public static String sanitizeObject(Object input) {
        if (input == null) {
            return null;
        }
        try {
            return Encode.forHtml(String.valueOf(input));
        } catch (Exception e) {
            return "[Unable to display value]";
        }
    }
}
