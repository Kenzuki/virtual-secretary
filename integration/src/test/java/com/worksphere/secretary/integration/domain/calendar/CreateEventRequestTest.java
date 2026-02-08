package com.worksphere.secretary.integration.domain.calendar;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CreateEventRequestTest {

    private static final Instant START = Instant.parse("2026-03-15T10:00:00Z");
    private static final Instant END = Instant.parse("2026-03-15T11:00:00Z");

    @Test
    @DisplayName("should create request with required fields")
    void shouldCreateRequestWithRequiredFields() {
        CreateEventRequest request = new CreateEventRequest(
                "Team Meeting", "Discuss roadmap", START, END, null, null
        );

        assertThat(request.summary()).isEqualTo("Team Meeting");
        assertThat(request.description()).isEqualTo("Discuss roadmap");
        assertThat(request.startTime()).isEqualTo(START);
        assertThat(request.endTime()).isEqualTo(END);
        assertThat(request.attendees()).isEmpty();
    }

    @Test
    @DisplayName("should convert to TimeSlot")
    void shouldConvertToTimeSlot() {
        CreateEventRequest request = new CreateEventRequest(
                "Meeting", null, START, END, null, null
        );

        TimeSlot slot = request.toTimeSlot();

        assertThat(slot.startTime()).isEqualTo(START);
        assertThat(slot.endTime()).isEqualTo(END);
    }

    @Test
    @DisplayName("should copy attendees defensively")
    void shouldCopyAttendeesDefensively() {
        List<Attendee> attendees = List.of(new Attendee("a@b.com", "A"));
        CreateEventRequest request = new CreateEventRequest(
                "Meeting", null, START, END, null, attendees
        );

        assertThatThrownBy(() -> request.attendees().add(new Attendee("x@y.com", "X")))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("should throw for null summary")
    void shouldThrowForNullSummary() {
        assertThatThrownBy(() -> new CreateEventRequest(null, null, START, END, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("summary cannot be null or blank");
    }

    @Test
    @DisplayName("should throw for null startTime")
    void shouldThrowForNullStartTime() {
        assertThatThrownBy(() -> new CreateEventRequest("Meeting", null, null, END, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("startTime cannot be null");
    }

    @Test
    @DisplayName("should throw for null endTime")
    void shouldThrowForNullEndTime() {
        assertThatThrownBy(() -> new CreateEventRequest("Meeting", null, START, null, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("endTime cannot be null");
    }

    @Test
    @DisplayName("should throw when end not after start")
    void shouldThrowWhenEndNotAfterStart() {
        assertThatThrownBy(() -> new CreateEventRequest("Meeting", null, END, START, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("endTime must be after startTime");
    }
}
