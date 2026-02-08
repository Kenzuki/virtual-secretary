package com.worksphere.secretary.integration.domain.calendar;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AttendeeTest {

    @Test
    @DisplayName("should create attendee with full constructor")
    void shouldCreateAttendeeWithFullConstructor() {
        Attendee attendee = new Attendee("john@example.com", "John Doe", AttendeeStatus.ACCEPTED, true);

        assertThat(attendee.email()).isEqualTo("john@example.com");
        assertThat(attendee.displayName()).isEqualTo("John Doe");
        assertThat(attendee.responseStatus()).isEqualTo(AttendeeStatus.ACCEPTED);
        assertThat(attendee.organizer()).isTrue();
    }

    @Test
    @DisplayName("should create attendee with convenience constructor")
    void shouldCreateAttendeeWithConvenienceConstructor() {
        Attendee attendee = new Attendee("jane@example.com", "Jane Doe");

        assertThat(attendee.email()).isEqualTo("jane@example.com");
        assertThat(attendee.displayName()).isEqualTo("Jane Doe");
        assertThat(attendee.responseStatus()).isEqualTo(AttendeeStatus.NEEDS_ACTION);
        assertThat(attendee.organizer()).isFalse();
    }

    @Test
    @DisplayName("should default null responseStatus to NEEDS_ACTION")
    void shouldDefaultNullResponseStatusToNeedsAction() {
        Attendee attendee = new Attendee("a@b.com", "A", null, false);

        assertThat(attendee.responseStatus()).isEqualTo(AttendeeStatus.NEEDS_ACTION);
    }

    @Test
    @DisplayName("should throw for null email")
    void shouldThrowForNullEmail() {
        assertThatThrownBy(() -> new Attendee(null, "Name"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("email cannot be null or blank");
    }

    @Test
    @DisplayName("should throw for blank email")
    void shouldThrowForBlankEmail() {
        assertThatThrownBy(() -> new Attendee("   ", "Name"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("email cannot be null or blank");
    }
}
