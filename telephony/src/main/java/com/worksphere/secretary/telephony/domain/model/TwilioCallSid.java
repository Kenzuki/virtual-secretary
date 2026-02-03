package com.worksphere.secretary.telephony.domain.model;

import com.worksphere.secretary.domain.core.ValueObject;
import org.jspecify.annotations.NonNull;

import java.util.Objects;

/**
 * Value object representing a Twilio Call SID (Session Identifier).
 * <p>
 * Twilio Call SIDs start with "CA" followed by 32 hexadecimal characters.
 * Example: CA12345678901234567890123456789012
 */
public record TwilioCallSid(String value) implements ValueObject {

    public TwilioCallSid {
        Objects.requireNonNull(value, "Twilio Call SID cannot be null");
        if (value.isBlank()) {
            throw new IllegalArgumentException("Twilio Call SID cannot be blank");
        }
        if (!value.startsWith("CA")) {
            throw new IllegalArgumentException("Invalid Twilio Call SID format: must start with 'CA'");
        }
        if (value.length() != 34) {
            throw new IllegalArgumentException("Invalid Twilio Call SID length: must be 34 characters");
        }
    }

    /**
     * Factory method for creating a TwilioCallSid from a string.
     *
     * @param value the Call SID string
     * @return a new TwilioCallSid instance
     */
    public static TwilioCallSid of(String value) {
        return new TwilioCallSid(value);
    }

    @Override
    public @NonNull String toString() {
        return value;
    }
}
