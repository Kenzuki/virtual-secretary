package com.worksphere.secretary.integration.domain.calendar;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AvailabilityQueryTest {

    private static final Instant START = Instant.parse("2026-03-15T09:00:00Z");
    private static final Instant END = Instant.parse("2026-03-15T17:00:00Z");

    @Test
    @DisplayName("should create query without slot interval")
    void shouldCreateQueryWithoutSlotInterval() {
        AvailabilityQuery query = AvailabilityQuery.of(START, END, 60);

        assertThat(query.startTime()).isEqualTo(START);
        assertThat(query.endTime()).isEqualTo(END);
        assertThat(query.serviceDurationMinutes()).isEqualTo(60);
        assertThat(query.slotIntervalMinutes()).isNull();
    }

    @Test
    @DisplayName("should create query with explicit slot interval")
    void shouldCreateQueryWithSlotInterval() {
        AvailabilityQuery query = AvailabilityQuery.withInterval(START, END, 60, 30);

        assertThat(query.slotIntervalMinutes()).isEqualTo(30);
    }

    @Test
    @DisplayName("should throw for null startTime")
    void shouldThrowForNullStartTime() {
        assertThatThrownBy(() -> AvailabilityQuery.of(null, END, 60))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("should throw for null endTime")
    void shouldThrowForNullEndTime() {
        assertThatThrownBy(() -> AvailabilityQuery.of(START, null, 60))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("should throw when end not after start")
    void shouldThrowWhenEndNotAfterStart() {
        assertThatThrownBy(() -> AvailabilityQuery.of(END, START, 60))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("endTime must be after startTime");
    }

    @Test
    @DisplayName("should throw for zero service duration")
    void shouldThrowForZeroServiceDuration() {
        assertThatThrownBy(() -> AvailabilityQuery.of(START, END, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("serviceDurationMinutes must be positive");
    }

    @Test
    @DisplayName("should throw for negative service duration")
    void shouldThrowForNegativeServiceDuration() {
        assertThatThrownBy(() -> AvailabilityQuery.of(START, END, -30))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("serviceDurationMinutes must be positive");
    }

    @Test
    @DisplayName("should throw for zero slot interval")
    void shouldThrowForZeroSlotInterval() {
        assertThatThrownBy(() -> AvailabilityQuery.withInterval(START, END, 60, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("slotIntervalMinutes must be positive");
    }
}
