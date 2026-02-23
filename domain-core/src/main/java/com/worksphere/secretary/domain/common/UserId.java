package com.worksphere.secretary.domain.common;

import com.worksphere.secretary.domain.core.ValueObject;
import com.worksphere.secretary.domain.exception.ValidationException;

import java.util.UUID;

/**
 * Value Object representing a User identifier.
 * Immutable and validated.
 */
public record UserId(UUID value) implements ValueObject {

    public UserId {
        if (value == null) {
            throw new ValidationException("UserId cannot be null");
        }
    }

    public static UserId of(UUID value) {
        return new UserId(value);
    }

    public static UserId of(String value) {
        if (value == null) {
            throw new ValidationException("UserId cannot be null");
        }
        try {
            return new UserId(UUID.fromString(value));
        } catch (IllegalArgumentException e) {
            throw new ValidationException("Invalid UserId format: " + value, e);
        }
    }

    public static UserId generate() {
        return new UserId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
