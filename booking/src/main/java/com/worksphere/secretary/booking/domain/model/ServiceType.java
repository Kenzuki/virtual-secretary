package com.worksphere.secretary.booking.domain.model;

import com.worksphere.secretary.domain.core.ValueObject;
import com.worksphere.secretary.domain.exception.ValidationException;

import java.time.Duration;
import java.util.Objects;

/**
 * Value Object representing a service that can be booked.
 * Contains the service name and default duration.
 */
public record ServiceType(String name, Duration duration) implements ValueObject {

    public ServiceType {
        Objects.requireNonNull(name, "Service name cannot be null");
        Objects.requireNonNull(duration, "Service duration cannot be null");

        if (name.isBlank()) {
            throw new ValidationException("Service name cannot be blank");
        }
        if (duration.isNegative() || duration.isZero()) {
            throw new ValidationException("Service duration must be positive");
        }
    }

    public static ServiceType of(String name, Duration duration) {
        return new ServiceType(name, duration);
    }

    public static ServiceType of(String name, int durationMinutes) {
        return new ServiceType(name, Duration.ofMinutes(durationMinutes));
    }

    public int getDurationMinutes() {
        return (int) duration.toMinutes();
    }
}
