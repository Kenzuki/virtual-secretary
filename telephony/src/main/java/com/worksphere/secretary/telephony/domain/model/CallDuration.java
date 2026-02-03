package com.worksphere.secretary.telephony.domain.model;

import com.worksphere.secretary.domain.core.ValueObject;

/**
 * Value object representing the duration of a phone call in seconds.
 */
public record CallDuration(int seconds) implements ValueObject {

    public CallDuration {
        if (seconds < 0) {
            throw new IllegalArgumentException("Call duration cannot be negative");
        }
    }

    /**
     * Factory method for creating a CallDuration from seconds.
     *
     * @param seconds the duration in seconds
     * @return a new CallDuration instance
     */
    public static CallDuration ofSeconds(int seconds) {
        return new CallDuration(seconds);
    }

    /**
     * Factory method for zero duration.
     *
     * @return a CallDuration of zero seconds
     */
    public static CallDuration zero() {
        return new CallDuration(0);
    }

    /**
     * Converts the duration to a human-readable format (MM:SS).
     *
     * @return formatted duration string
     */
    public String toHumanReadable() {
        int minutes = seconds / 60;
        int remainingSeconds = seconds % 60;
        return String.format("%d:%02d", minutes, remainingSeconds);
    }

    /**
     * Checks if the call duration is zero.
     *
     * @return true if duration is zero
     */
    public boolean isZero() {
        return seconds == 0;
    }
}
