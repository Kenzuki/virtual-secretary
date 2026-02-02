package com.worksphere.secretary.booking.domain.model;

import com.worksphere.secretary.domain.core.ValueObject;
import com.worksphere.secretary.domain.exception.ValidationException;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.time.Duration;
import java.util.Objects;

/**
 * Value Object representing a service that can be booked.
 * Contains the service name and default duration.
 */
@Embeddable
public class ServiceType implements ValueObject {

    @Column(name = "service_name", nullable = false)
    private String name;

    @Column(name = "service_duration", nullable = false)
    private long durationMinutes;

    protected ServiceType() {
        // For JPA
    }

    private ServiceType(String name, Duration duration) {
        Objects.requireNonNull(name, "Service name cannot be null");
        Objects.requireNonNull(duration, "Service duration cannot be null");

        if (name.isBlank()) {
            throw new ValidationException("Service name cannot be blank");
        }
        if (duration.isNegative() || duration.isZero()) {
            throw new ValidationException("Service duration must be positive");
        }

        this.name = name;
        this.durationMinutes = duration.toMinutes();
    }

    public static ServiceType of(String name, Duration duration) {
        return new ServiceType(name, duration);
    }

    public static ServiceType of(String name, int durationMinutes) {
        return new ServiceType(name, Duration.ofMinutes(durationMinutes));
    }

    public String name() {
        return name;
    }

    public Duration duration() {
        return Duration.ofMinutes(durationMinutes);
    }

    public int getDurationMinutes() {
        return (int) durationMinutes;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ServiceType that = (ServiceType) o;
        return durationMinutes == that.durationMinutes && Objects.equals(name, that.name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, durationMinutes);
    }

    @Override
    public String toString() {
        return "ServiceType{name='" + name + "', duration=" + duration() + "}";
    }
}
