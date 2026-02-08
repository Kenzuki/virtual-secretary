package com.worksphere.secretary.integration.domain.calendar;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TimeSlotTest {

    private static final Instant START = Instant.parse("2026-03-15T10:00:00Z");
    private static final Instant END = Instant.parse("2026-03-15T11:00:00Z");

    @Test
    @DisplayName("should create valid time slot")
    void shouldCreateValidTimeSlot() {
        TimeSlot slot = new TimeSlot(START, END);

        assertThat(slot.startTime()).isEqualTo(START);
        assertThat(slot.endTime()).isEqualTo(END);
    }

    @Test
    @DisplayName("should calculate duration")
    void shouldCalculateDuration() {
        TimeSlot slot = new TimeSlot(START, END);

        assertThat(slot.duration()).isEqualTo(Duration.ofHours(1));
    }

    @Test
    @DisplayName("should throw for null startTime")
    void shouldThrowForNullStartTime() {
        assertThatThrownBy(() -> new TimeSlot(null, END))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("startTime cannot be null");
    }

    @Test
    @DisplayName("should throw for null endTime")
    void shouldThrowForNullEndTime() {
        assertThatThrownBy(() -> new TimeSlot(START, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("endTime cannot be null");
    }

    @Test
    @DisplayName("should throw when end is not after start")
    void shouldThrowWhenEndNotAfterStart() {
        assertThatThrownBy(() -> new TimeSlot(END, START))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("endTime must be after startTime");
    }

    @Test
    @DisplayName("should throw when end equals start")
    void shouldThrowWhenEndEqualsStart() {
        assertThatThrownBy(() -> new TimeSlot(START, START))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("endTime must be after startTime");
    }

    @Test
    @DisplayName("should detect overlapping slots")
    void shouldDetectOverlappingSlots() {
        TimeSlot slot1 = new TimeSlot(START, END);
        TimeSlot slot2 = new TimeSlot(
                Instant.parse("2026-03-15T10:30:00Z"),
                Instant.parse("2026-03-15T11:30:00Z")
        );

        assertThat(slot1.overlaps(slot2)).isTrue();
        assertThat(slot2.overlaps(slot1)).isTrue();
    }

    @Test
    @DisplayName("should not detect overlap for adjacent slots")
    void shouldNotDetectOverlapForAdjacentSlots() {
        TimeSlot slot1 = new TimeSlot(START, END);
        TimeSlot slot2 = new TimeSlot(END, Instant.parse("2026-03-15T12:00:00Z"));

        assertThat(slot1.overlaps(slot2)).isFalse();
        assertThat(slot2.overlaps(slot1)).isFalse();
    }

    @Test
    @DisplayName("should not detect overlap for non-overlapping slots")
    void shouldNotDetectOverlapForNonOverlappingSlots() {
        TimeSlot slot1 = new TimeSlot(START, END);
        TimeSlot slot2 = new TimeSlot(
                Instant.parse("2026-03-15T12:00:00Z"),
                Instant.parse("2026-03-15T13:00:00Z")
        );

        assertThat(slot1.overlaps(slot2)).isFalse();
    }

    @Test
    @DisplayName("should check if instant is contained")
    void shouldCheckContainsInstant() {
        TimeSlot slot = new TimeSlot(START, END);

        assertThat(slot.contains(START)).isTrue();
        assertThat(slot.contains(Instant.parse("2026-03-15T10:30:00Z"))).isTrue();
        assertThat(slot.contains(END)).isFalse();
        assertThat(slot.contains(Instant.parse("2026-03-15T09:59:59Z"))).isFalse();
    }

    @Test
    @DisplayName("should check if time slot is contained")
    void shouldCheckContainsTimeSlot() {
        TimeSlot outer = new TimeSlot(START, Instant.parse("2026-03-15T12:00:00Z"));
        TimeSlot inner = new TimeSlot(
                Instant.parse("2026-03-15T10:30:00Z"),
                Instant.parse("2026-03-15T11:00:00Z")
        );

        assertThat(outer.contains(inner)).isTrue();
        assertThat(inner.contains(outer)).isFalse();
    }
}
