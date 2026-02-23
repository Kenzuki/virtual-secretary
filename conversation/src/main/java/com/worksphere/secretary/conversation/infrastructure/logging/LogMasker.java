package com.worksphere.secretary.conversation.infrastructure.logging;

/**
 * Utility class for masking PII (Personally Identifiable Information) in log output.
 */
public final class LogMasker {

    private static final java.util.regex.Pattern PHONE_PATTERN =
            java.util.regex.Pattern.compile("\\+?\\d[\\d\\s\\-().]{6,}\\d");
    private static final java.util.regex.Pattern EMAIL_PATTERN =
            java.util.regex.Pattern.compile("[a-zA-Z0-9._%+\\-]+@[a-zA-Z0-9.\\-]+\\.[a-zA-Z]{2,}");

    private LogMasker() {
        // utility class
    }

    /**
     * Returns a masked preview of the transcript (first 50 chars) with phone numbers
     * and email addresses replaced by placeholders.
     *
     * @param transcript the full transcript, may be null
     * @return masked preview string, or null if input is null
     */
    public static String maskTranscript(String transcript) {
        if (transcript == null) {
            return null;
        }
        String preview = transcript.substring(0, Math.min(50, transcript.length()));
        preview = PHONE_PATTERN.matcher(preview).replaceAll("[PHONE]");
        preview = EMAIL_PATTERN.matcher(preview).replaceAll("[EMAIL]");
        return preview;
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

    /**
     * Masks the local part of an email address (before @), showing only the first character.
     * <p>
     * Examples:
     * <ul>
     *   <li>{@code null} → {@code null}</li>
     *   <li>{@code "jan.kowalski@example.com"} → {@code "j***@example.com"}</li>
     *   <li>{@code "a@b.com"} → {@code "a***@b.com"}</li>
     * </ul>
     *
     * @param email the email address to mask, may be null
     * @return masked email address, or null if input is null
     */
    public static String maskEmail(String email) {
        if (email == null) {
            return null;
        }
        int atIndex = email.indexOf('@');
        if (atIndex <= 0) {
            return "***";
        }
        return email.charAt(0) + "***" + email.substring(atIndex);
    }
}
