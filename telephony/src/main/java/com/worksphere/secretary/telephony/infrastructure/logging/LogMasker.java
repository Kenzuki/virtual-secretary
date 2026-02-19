package com.worksphere.secretary.telephony.infrastructure.logging;

/**
 * Utility class for masking PII (Personally Identifiable Information) in log output.
 * <p>
 * Phone numbers are masked to show only the last 4 digits, matching the format
 * used by {@code CallerId.masked()} in the conversation domain model.
 */
public final class LogMasker {

    private LogMasker() {
        // utility class
    }

    /**
     * Masks a phone number for safe logging, showing only the last 4 digits.
     * <p>
     * Examples:
     * <ul>
     *   <li>{@code null} → {@code null}</li>
     *   <li>{@code "+48"} → {@code "***"}</li>
     *   <li>{@code "+48123456789"} → {@code "***6789"}</li>
     * </ul>
     *
     * @param phoneNumber the phone number to mask, may be null
     * @return masked phone number, or null if input is null
     */
    public static String maskPhoneNumber(String phoneNumber) {
        if (phoneNumber == null) {
            return null;
        }
        if (phoneNumber.length() <= 4) {
            return "***";
        }
        return "***" + phoneNumber.substring(phoneNumber.length() - 4);
    }
}
