package com.worksphere.secretary.telephony.infrastructure.security;

/**
 * Thrown when a recording download token is missing, expired, or has an invalid signature.
 */
public class RecordingTokenException extends RuntimeException {

    public RecordingTokenException(String message) {
        super(message);
    }

    public RecordingTokenException(String message, Throwable cause) {
        super(message, cause);
    }
}
