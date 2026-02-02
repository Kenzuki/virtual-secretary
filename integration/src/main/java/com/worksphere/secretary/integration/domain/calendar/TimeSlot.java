package com.worksphere.secretary.integration.domain.calendar;

import java.time.Duration;
import java.time.Instant;

public record TimeSlot(
        Instant startTime,
        Instant endTime
) {
    public TimeSlot {
        if (startTime == null) {
            throw new IllegalArgumentException("startTime cannot be null");
        }
        if (endTime == null) {
            throw new IllegalArgumentException("endTime cannot be null");
        }
        if (!endTime.isAfter(startTime)) {
            throw new IllegalArgumentException("endTime must be after startTime");
        }
    }

    public Duration duration() {
        return Duration.between(startTime, endTime);
    }

    public boolean overlaps(TimeSlot other) {
        return startTime.isBefore(other.endTime) && endTime.isAfter(other.startTime);
    }

    public boolean contains(Instant instant) {
        return !instant.isBefore(startTime) && instant.isBefore(endTime);
    }

    public boolean contains(TimeSlot other) {
        return !other.startTime.isBefore(startTime) && !other.endTime.isAfter(endTime);
    }
}
