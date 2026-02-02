package com.worksphere.secretary.integration.domain.calendar;

import java.time.Instant;
import java.util.List;

public record CreateEventRequest(
        String summary,
        String description,
        Instant startTime,
        Instant endTime,
        String location,
        List<Attendee> attendees
) {
    public CreateEventRequest {
        if (summary == null || summary.isBlank()) {
            throw new IllegalArgumentException("summary cannot be null or blank");
        }
        if (startTime == null) {
            throw new IllegalArgumentException("startTime cannot be null");
        }
        if (endTime == null) {
            throw new IllegalArgumentException("endTime cannot be null");
        }
        if (!endTime.isAfter(startTime)) {
            throw new IllegalArgumentException("endTime must be after startTime");
        }
        if (attendees == null) {
            attendees = List.of();
        } else {
            attendees = List.copyOf(attendees);
        }
    }

    public TimeSlot toTimeSlot() {
        return new TimeSlot(startTime, endTime);
    }
}
