package com.worksphere.secretary.telephony.exception;

import com.worksphere.secretary.domain.exception.DomainException;

/**
 * Exception thrown when speech processing operations fail.
 */
public class SpeechProcessingException extends DomainException {

    public SpeechProcessingException(String message) {
        super(message);
    }

    public SpeechProcessingException(String message, Throwable cause) {
        super(message, cause);
    }
}
