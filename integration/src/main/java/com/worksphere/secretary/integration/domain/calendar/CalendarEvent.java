package com.worksphere.secretary.integration.domain.calendar;

import java.time.Instant;
import java.util.List;

public record CalendarEvent(
        String id,
        String summary,
        String description,
        TimeSlot timeSlot,
        String location,
        List<Attendee> attendees,
        EventStatus status,
        Instant created,
        Instant updated,
        String htmlLink
) {
    public CalendarEvent {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("id cannot be null or blank");
        }
        if (summary == null || summary.isBlank()) {
            throw new IllegalArgumentException("summary cannot be null or blank");
        }
        if (timeSlot == null) {
            throw new IllegalArgumentException("timeSlot cannot be null");
        }
        if (status == null) {
            status = EventStatus.CONFIRMED;
        }
        if (attendees == null) {
            attendees = List.of();
        } else {
            attendees = List.copyOf(attendees);
        }
    }

    public boolean hasAttendees() {
        return !attendees.isEmpty();
    }

    public boolean isConfirmed() {
        return status == EventStatus.CONFIRMED;
    }

    public boolean isCancelled() {
        return status == EventStatus.CANCELLED;
    }
}
