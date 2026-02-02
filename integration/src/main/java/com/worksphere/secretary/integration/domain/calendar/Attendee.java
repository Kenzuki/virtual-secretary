package com.worksphere.secretary.integration.domain.calendar;

public record Attendee(
        String email,
        String displayName,
        AttendeeStatus responseStatus,
        boolean organizer
) {
    public Attendee {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("email cannot be null or blank");
        }
        if (responseStatus == null) {
            responseStatus = AttendeeStatus.NEEDS_ACTION;
        }
    }

    public Attendee(String email, String displayName) {
        this(email, displayName, AttendeeStatus.NEEDS_ACTION, false);
    }
}
