package com.worksphere.secretary.domain.exception;

/**
 * Exception thrown when domain validation fails.
 */
public class ValidationException extends DomainException {

    public ValidationException(String message) {
        super(message);
    }

    public ValidationException(String message, Throwable cause) {
        super(message, cause);
    }
}
