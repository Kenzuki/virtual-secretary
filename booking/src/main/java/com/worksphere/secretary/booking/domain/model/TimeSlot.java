package com.worksphere.secretary.booking.domain.model;

import com.worksphere.secretary.domain.core.ValueObject;
import com.worksphere.secretary.domain.exception.ValidationException;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Value Object representing a time slot with start time and duration.
 * Immutable and validated with business logic for time slot operations.
 */
@Embeddable
public class TimeSlot implements ValueObject {

    @Column(name = "start_time", nullable = false)
    private LocalDateTime start;

    @Column(name = "duration", nullable = false)
    private long durationMinutes;

    protected TimeSlot() {
        // For JPA
    }

    private TimeSlot(LocalDateTime start, Duration duration) {
        Objects.requireNonNull(start, "Start time cannot be null");
        Objects.requireNonNull(duration, "Duration cannot be null");

        if (duration.isNegative() || duration.isZero()) {
            throw new ValidationException("Duration must be positive");
        }

        this.start = start;
        this.durationMinutes = duration.toMinutes();
    }

    public static TimeSlot of(LocalDateTime start, Duration duration) {
        return new TimeSlot(start, duration);
    }

    public static TimeSlot of(LocalDateTime start, int durationMinutes) {
        return new TimeSlot(start, Duration.ofMinutes(durationMinutes));
    }

    public LocalDateTime start() {
        return start;
    }

    public Duration duration() {
        return Duration.ofMinutes(durationMinutes);
    }

    public LocalDateTime end() {
        return start.plus(duration());
    }

    public boolean overlapsWith(TimeSlot other) {
        Objects.requireNonNull(other, "Other time slot cannot be null");
        return start.isBefore(other.end()) && end().isAfter(other.start());
    }

    public boolean contains(LocalDateTime time) {
        Objects.requireNonNull(time, "Time cannot be null");
        return !time.isBefore(start) && time.isBefore(end());
    }

    public boolean isBefore(TimeSlot other) {
        Objects.requireNonNull(other, "Other time slot cannot be null");
        return end().isBefore(other.start()) || end().equals(other.start());
    }

    public boolean isAfter(TimeSlot other) {
        Objects.requireNonNull(other, "Other time slot cannot be null");
        return start.isAfter(other.end()) || start.equals(other.end());
    }

    public int getDurationMinutes() {
        return (int) durationMinutes;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        TimeSlot timeSlot = (TimeSlot) o;
        return durationMinutes == timeSlot.durationMinutes && Objects.equals(start, timeSlot.start);
    }

    @Override
    public int hashCode() {
        return Objects.hash(start, durationMinutes);
    }

    @Override
    public String toString() {
        return "TimeSlot{start=" + start + ", duration=" + duration() + "}";
    }
}
