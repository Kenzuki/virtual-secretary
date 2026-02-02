package com.worksphere.secretary.booking.domain.model;

import com.worksphere.secretary.domain.core.ValueObject;
import com.worksphere.secretary.domain.exception.ValidationException;
import org.jspecify.annotations.NonNull;

import java.util.UUID;

/**
 * Value Object representing a Customer identifier.
 * Immutable and validated.
 */
public record CustomerId(UUID value) implements ValueObject {

    public CustomerId {
        if (value == null) {
            throw new ValidationException("CustomerId cannot be null");
        }
    }

    public static CustomerId of(UUID value) {
        return new CustomerId(value);
    }

    public static CustomerId of(String value) {
        try {
            return new CustomerId(UUID.fromString(value));
        } catch (IllegalArgumentException e) {
            throw new ValidationException("Invalid CustomerId format: " + value, e);
        }
    }

    public static CustomerId generate() {
        return new CustomerId(UUID.randomUUID());
    }

    @Override
    public @NonNull String toString() {
        return value.toString();
    }
}
