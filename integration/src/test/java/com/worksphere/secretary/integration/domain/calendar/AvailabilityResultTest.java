package com.worksphere.secretary.integration.domain.calendar;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AvailabilityResultTest {

    private static final TimeSlot MORNING = new TimeSlot(
            Instant.parse("2026-03-15T09:00:00Z"),
            Instant.parse("2026-03-15T10:00:00Z")
    );
    private static final TimeSlot AFTERNOON = new TimeSlot(
            Instant.parse("2026-03-15T13:00:00Z"),
            Instant.parse("2026-03-15T14:00:00Z")
    );

    @Test
    @DisplayName("should create result with null lists defaulting to empty")
    void shouldDefaultNullListsToEmpty() {
        AvailabilityResult result = new AvailabilityResult(null, null);

        assertThat(result.busySlots()).isEmpty();
        assertThat(result.freeSlots()).isEmpty();
    }

    @Test
    @DisplayName("should return unmodifiable lists")
    void shouldReturnUnmodifiableLists() {
        AvailabilityResult result = new AvailabilityResult(List.of(MORNING), List.of(AFTERNOON));

        assertThatThrownBy(() -> result.busySlots().add(AFTERNOON))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> result.freeSlots().add(MORNING))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("should detect slot availability when no conflicts")
    void shouldDetectSlotAvailabilityWhenNoConflicts() {
        AvailabilityResult result = new AvailabilityResult(List.of(MORNING), List.of(AFTERNOON));
        TimeSlot requested = new TimeSlot(
                Instant.parse("2026-03-15T15:00:00Z"),
                Instant.parse("2026-03-15T16:00:00Z")
        );

        assertThat(result.isAvailable(requested)).isTrue();
    }

    @Test
    @DisplayName("should detect slot unavailability when conflicts exist")
    void shouldDetectSlotUnavailabilityWhenConflictsExist() {
        AvailabilityResult result = new AvailabilityResult(List.of(MORNING), List.of());
        TimeSlot requested = new TimeSlot(
                Instant.parse("2026-03-15T09:30:00Z"),
                Instant.parse("2026-03-15T10:30:00Z")
        );

        assertThat(result.isAvailable(requested)).isFalse();
    }

    @Test
    @DisplayName("should check if any availability exists")
    void shouldCheckAnyAvailability() {
        AvailabilityResult withFree = new AvailabilityResult(List.of(), List.of(AFTERNOON));
        AvailabilityResult noFree = new AvailabilityResult(List.of(MORNING), List.of());

        assertThat(withFree.hasAnyAvailability()).isTrue();
        assertThat(noFree.hasAnyAvailability()).isFalse();
    }

    @Test
    @DisplayName("should check if completely busy")
    void shouldCheckCompletelyBusy() {
        AvailabilityResult busy = new AvailabilityResult(List.of(MORNING), List.of());
        AvailabilityResult notBusy = new AvailabilityResult(List.of(), List.of());
        AvailabilityResult mixed = new AvailabilityResult(List.of(MORNING), List.of(AFTERNOON));

        assertThat(busy.isCompletelyBusy()).isTrue();
        assertThat(notBusy.isCompletelyBusy()).isFalse();
        assertThat(mixed.isCompletelyBusy()).isFalse();
    }
}
