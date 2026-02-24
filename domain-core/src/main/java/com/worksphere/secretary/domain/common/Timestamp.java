package com.worksphere.secretary.domain.common;

import com.worksphere.secretary.domain.core.ValueObject;
import com.worksphere.secretary.domain.exception.ValidationException;

import java.time.Instant;

/**
 * Value Object representing a point in time.
 * Immutable and validated.
 */
public record Timestamp(Instant value) implements ValueObject {

    public Timestamp {
        if (value == null) {
            throw new ValidationException("Timestamp cannot be null");
        }
    }

    public static Timestamp of(Instant value) {
        return new Timestamp(value);
    }

    public static Timestamp now() {
        return new Timestamp(Instant.now());
    }

    public boolean isBefore(Timestamp other) {
        if (other == null) {
            throw new ValidationException("Timestamp argument cannot be null");
        }
        return value.isBefore(other.value);
    }

    public boolean isAfter(Timestamp other) {
        if (other == null) {
            throw new ValidationException("Timestamp argument cannot be null");
        }
        return value.isAfter(other.value);
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
