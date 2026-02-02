package com.worksphere.secretary.integration.domain.calendar;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record UpdateEventRequest(
        Optional<String> summary,
        Optional<String> description,
        Optional<Instant> startTime,
        Optional<Instant> endTime,
        Optional<String> location,
        Optional<List<Attendee>> attendees
) {
    public UpdateEventRequest {
        summary = Objects.requireNonNullElse(summary, Optional.empty());
        description = Objects.requireNonNullElse(description, Optional.empty());
        startTime = Objects.requireNonNullElse(startTime, Optional.empty());
        endTime = Objects.requireNonNullElse(endTime, Optional.empty());
        location = Objects.requireNonNullElse(location, Optional.empty());
        attendees = Objects.requireNonNullElse(attendees, Optional.empty());
    }

    public boolean hasUpdates() {
        return summary.isPresent()
            || description.isPresent()
            || startTime.isPresent()
            || endTime.isPresent()
            || location.isPresent()
            || attendees.isPresent();
    }

    public void validateTimeRange() {
        if (startTime.isPresent() && endTime.isPresent()) {
            if (!endTime.get().isAfter(startTime.get())) {
                throw new IllegalArgumentException("endTime must be after startTime");
            }
        }
    }
}
