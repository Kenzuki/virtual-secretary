package com.worksphere.secretary.integration.domain.calendar;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CalendarEventTest {

    private static final TimeSlot TIME_SLOT = new TimeSlot(
            Instant.parse("2026-03-15T10:00:00Z"),
            Instant.parse("2026-03-15T11:00:00Z")
    );

    @Test
    @DisplayName("should create calendar event with defaults")
    void shouldCreateCalendarEventWithDefaults() {
        CalendarEvent event = new CalendarEvent(
                "evt-123", "Team Meeting", null, TIME_SLOT,
                null, null, null, null, null, null
        );

        assertThat(event.id()).isEqualTo("evt-123");
        assertThat(event.summary()).isEqualTo("Team Meeting");
        assertThat(event.timeSlot()).isEqualTo(TIME_SLOT);
        assertThat(event.status()).isEqualTo(EventStatus.CONFIRMED);
        assertThat(event.attendees()).isEmpty();
    }

    @Test
    @DisplayName("should create calendar event with attendees")
    void shouldCreateCalendarEventWithAttendees() {
        List<Attendee> attendees = List.of(
                new Attendee("a@b.com", "A"),
                new Attendee("c@d.com", "C")
        );
        CalendarEvent event = new CalendarEvent(
                "evt-1", "Meeting", null, TIME_SLOT,
                "Room A", attendees, EventStatus.CONFIRMED, null, null, null
        );

        assertThat(event.hasAttendees()).isTrue();
        assertThat(event.attendees()).hasSize(2);
    }

    @Test
    @DisplayName("should return unmodifiable attendees list")
    void shouldReturnUnmodifiableAttendees() {
        CalendarEvent event = new CalendarEvent(
                "evt-1", "Meeting", null, TIME_SLOT,
                null, List.of(new Attendee("a@b.com", "A")), null, null, null, null
        );

        assertThatThrownBy(() -> event.attendees().add(new Attendee("x@y.com", "X")))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("should identify confirmed status")
    void shouldIdentifyConfirmedStatus() {
        CalendarEvent event = new CalendarEvent(
                "evt-1", "Meeting", null, TIME_SLOT,
                null, null, EventStatus.CONFIRMED, null, null, null
        );

        assertThat(event.isConfirmed()).isTrue();
        assertThat(event.isCancelled()).isFalse();
    }

    @Test
    @DisplayName("should identify cancelled status")
    void shouldIdentifyCancelledStatus() {
        CalendarEvent event = new CalendarEvent(
                "evt-1", "Meeting", null, TIME_SLOT,
                null, null, EventStatus.CANCELLED, null, null, null
        );

        assertThat(event.isCancelled()).isTrue();
        assertThat(event.isConfirmed()).isFalse();
    }

    @Test
    @DisplayName("should throw for null id")
    void shouldThrowForNullId() {
        assertThatThrownBy(() -> new CalendarEvent(
                null, "Meeting", null, TIME_SLOT, null, null, null, null, null, null
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("id cannot be null or blank");
    }

    @Test
    @DisplayName("should throw for null summary")
    void shouldThrowForNullSummary() {
        assertThatThrownBy(() -> new CalendarEvent(
                "evt-1", null, null, TIME_SLOT, null, null, null, null, null, null
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("summary cannot be null or blank");
    }

    @Test
    @DisplayName("should throw for null timeSlot")
    void shouldThrowForNullTimeSlot() {
        assertThatThrownBy(() -> new CalendarEvent(
                "evt-1", "Meeting", null, null, null, null, null, null, null, null
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("timeSlot cannot be null");
    }
}
