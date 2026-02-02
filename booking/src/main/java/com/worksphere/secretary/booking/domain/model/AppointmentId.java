package com.worksphere.secretary.booking.domain.model;

import com.worksphere.secretary.domain.core.ValueObject;
import com.worksphere.secretary.domain.exception.ValidationException;
import org.jspecify.annotations.NonNull;

import java.util.UUID;

/**
 * Value Object representing an Appointment identifier.
 * Immutable and validated.
 */
public record AppointmentId(UUID value) implements ValueObject {

    public AppointmentId {
        if (value == null) {
            throw new ValidationException("AppointmentId cannot be null");
        }
    }

    public static AppointmentId of(UUID value) {
        return new AppointmentId(value);
    }

    public static AppointmentId of(String value) {
        try {
            return new AppointmentId(UUID.fromString(value));
        } catch (IllegalArgumentException e) {
            throw new ValidationException("Invalid AppointmentId format: " + value, e);
        }
    }

    public static AppointmentId generate() {
        return new AppointmentId(UUID.randomUUID());
    }

    @Override
    public @NonNull String toString() {
        return value.toString();
    }
}
