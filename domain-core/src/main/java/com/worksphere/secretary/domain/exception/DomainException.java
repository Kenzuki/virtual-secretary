package com.worksphere.secretary.domain.exception;

/**
 * Base exception for domain-level errors.
 * Represents business rule violations.
 */
public class DomainException extends RuntimeException {

    public DomainException(String message) {
        super(message);
    }

    public DomainException(String message, Throwable cause) {
        super(message, cause);
    }
}
