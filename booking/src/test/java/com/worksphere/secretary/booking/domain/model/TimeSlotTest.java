package com.worksphere.secretary.booking.domain.model;

import com.worksphere.secretary.domain.exception.ValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TimeSlotTest {

    private static final LocalDateTime START = LocalDateTime.of(2026, 3, 15, 10, 0);

    @Test
    @DisplayName("should calculate end time from start and duration")
    void shouldCalculateEndTime() {
        TimeSlot slot = TimeSlot.of(START, 60);

        assertThat(slot.start()).isEqualTo(START);
        assertThat(slot.end()).isEqualTo(START.plusMinutes(60));
    }

    @Test
    @DisplayName("should create slot using Duration factory")
    void shouldCreateWithDuration() {
        TimeSlot slot = TimeSlot.of(START, Duration.ofHours(1));

        assertThat(slot.getDurationMinutes()).isEqualTo(60);
        assertThat(slot.duration()).isEqualTo(Duration.ofMinutes(60));
    }

    @Test
    @DisplayName("should throw for negative duration")
    void shouldThrowForNegativeDuration() {
        assertThatThrownBy(() -> TimeSlot.of(START, -30))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Duration must be positive");
    }

    @Test
    @DisplayName("should throw for zero duration")
    void shouldThrowForZeroDuration() {
        assertThatThrownBy(() -> TimeSlot.of(START, 0))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Duration must be positive");
    }

    @Test
    @DisplayName("should detect overlapping time slots")
    void shouldDetectOverlappingSlots() {
        TimeSlot slot1 = TimeSlot.of(START, 60);
        TimeSlot slot2 = TimeSlot.of(START.plusMinutes(30), 60);

        assertThat(slot1.overlapsWith(slot2)).isTrue();
        assertThat(slot2.overlapsWith(slot1)).isTrue();
    }

    @Test
    @DisplayName("should not detect overlap for adjacent slots")
    void shouldNotDetectOverlapForAdjacentSlots() {
        TimeSlot slot1 = TimeSlot.of(START, 60);
        TimeSlot slot2 = TimeSlot.of(START.plusHours(1), 60);

        assertThat(slot1.overlapsWith(slot2)).isFalse();
        assertThat(slot2.overlapsWith(slot1)).isFalse();
    }

    @Test
    @DisplayName("should not detect overlap for non-overlapping slots")
    void shouldNotDetectOverlapForNonOverlappingSlots() {
        TimeSlot slot1 = TimeSlot.of(START, 60);
        TimeSlot slot2 = TimeSlot.of(START.plusHours(2), 60);

        assertThat(slot1.overlapsWith(slot2)).isFalse();
    }

    @Test
    @DisplayName("should detect contained time")
    void shouldDetectContainedTime() {
        TimeSlot slot = TimeSlot.of(START, 60);

        assertThat(slot.contains(START)).isTrue();
        assertThat(slot.contains(START.plusMinutes(30))).isTrue();
        assertThat(slot.contains(START.plusMinutes(59))).isTrue();
    }

    @Test
    @DisplayName("should not contain time outside slot")
    void shouldNotContainTimeOutsideSlot() {
        TimeSlot slot = TimeSlot.of(START, 60);

        assertThat(slot.contains(START.minusMinutes(1))).isFalse();
        assertThat(slot.contains(START.plusMinutes(60))).isFalse();
        assertThat(slot.contains(START.plusHours(2))).isFalse();
    }

    @Test
    @DisplayName("should correctly determine isBefore")
    void shouldDetermineIsBefore() {
        TimeSlot earlier = TimeSlot.of(START, 60);
        TimeSlot later = TimeSlot.of(START.plusHours(2), 60);

        assertThat(earlier.isBefore(later)).isTrue();
        assertThat(later.isBefore(earlier)).isFalse();
    }

    @Test
    @DisplayName("should consider adjacent slot as before")
    void shouldConsiderAdjacentSlotAsBefore() {
        TimeSlot slot1 = TimeSlot.of(START, 60);
        TimeSlot slot2 = TimeSlot.of(START.plusHours(1), 60);

        assertThat(slot1.isBefore(slot2)).isTrue();
    }

    @Test
    @DisplayName("should correctly determine isAfter")
    void shouldDetermineIsAfter() {
        TimeSlot earlier = TimeSlot.of(START, 60);
        TimeSlot later = TimeSlot.of(START.plusHours(2), 60);

        assertThat(later.isAfter(earlier)).isTrue();
        assertThat(earlier.isAfter(later)).isFalse();
    }

    @Test
    @DisplayName("should implement value-based equality")
    void shouldImplementValueBasedEquality() {
        TimeSlot slot1 = TimeSlot.of(START, 60);
        TimeSlot slot2 = TimeSlot.of(START, 60);

        assertThat(slot1).isEqualTo(slot2);
        assertThat(slot1.hashCode()).isEqualTo(slot2.hashCode());
    }
}
