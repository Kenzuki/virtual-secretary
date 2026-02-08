package com.worksphere.secretary.integration.domain.calendar;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UpdateEventRequestTest {

    private static final Instant START = Instant.parse("2026-03-15T10:00:00Z");
    private static final Instant END = Instant.parse("2026-03-15T11:00:00Z");

    @Test
    @DisplayName("should create empty update request")
    void shouldCreateEmptyUpdateRequest() {
        UpdateEventRequest request = new UpdateEventRequest(
                Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty()
        );

        assertThat(request.hasUpdates()).isFalse();
    }

    @Test
    @DisplayName("should detect updates when summary present")
    void shouldDetectUpdatesWhenSummaryPresent() {
        UpdateEventRequest request = new UpdateEventRequest(
                Optional.of("New Summary"), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty()
        );

        assertThat(request.hasUpdates()).isTrue();
    }

    @Test
    @DisplayName("should detect updates when any field present")
    void shouldDetectUpdatesWhenAnyFieldPresent() {
        assertThat(new UpdateEventRequest(
                Optional.empty(), Optional.of("desc"), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty()
        ).hasUpdates()).isTrue();

        assertThat(new UpdateEventRequest(
                Optional.empty(), Optional.empty(), Optional.of(START),
                Optional.empty(), Optional.empty(), Optional.empty()
        ).hasUpdates()).isTrue();

        assertThat(new UpdateEventRequest(
                Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.of(END), Optional.empty(), Optional.empty()
        ).hasUpdates()).isTrue();

        assertThat(new UpdateEventRequest(
                Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.of("Room A"), Optional.empty()
        ).hasUpdates()).isTrue();
    }

    @Test
    @DisplayName("should default null optionals to empty")
    void shouldDefaultNullOptionalsToEmpty() {
        UpdateEventRequest request = new UpdateEventRequest(null, null, null, null, null, null);

        assertThat(request.summary()).isEmpty();
        assertThat(request.description()).isEmpty();
        assertThat(request.startTime()).isEmpty();
        assertThat(request.endTime()).isEmpty();
        assertThat(request.location()).isEmpty();
        assertThat(request.attendees()).isEmpty();
        assertThat(request.hasUpdates()).isFalse();
    }

    @Test
    @DisplayName("should validate time range when both times present")
    void shouldValidateTimeRangeWhenBothTimesPresent() {
        UpdateEventRequest request = new UpdateEventRequest(
                Optional.empty(), Optional.empty(),
                Optional.of(START), Optional.of(END),
                Optional.empty(), Optional.empty()
        );

        // Should not throw
        request.validateTimeRange();
    }

    @Test
    @DisplayName("should throw on validateTimeRange when end before start")
    void shouldThrowOnValidateTimeRangeWhenEndBeforeStart() {
        UpdateEventRequest request = new UpdateEventRequest(
                Optional.empty(), Optional.empty(),
                Optional.of(END), Optional.of(START),
                Optional.empty(), Optional.empty()
        );

        assertThatThrownBy(request::validateTimeRange)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("endTime must be after startTime");
    }

    @Test
    @DisplayName("should not throw validateTimeRange when only one time present")
    void shouldNotThrowWhenOnlyOneTimePresent() {
        UpdateEventRequest request = new UpdateEventRequest(
                Optional.empty(), Optional.empty(),
                Optional.of(START), Optional.empty(),
                Optional.empty(), Optional.empty()
        );

        // Should not throw - only validates when both are present
        request.validateTimeRange();
    }
}
