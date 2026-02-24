package com.worksphere.secretary.domain.common;

import com.worksphere.secretary.domain.exception.ValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TimestampTest {

    @Test
    @DisplayName("should create Timestamp from Instant")
    void shouldCreateFromInstant() {
        Instant instant = Instant.parse("2026-01-15T10:00:00Z");
        Timestamp timestamp = Timestamp.of(instant);

        assertThat(timestamp.value()).isEqualTo(instant);
    }

    @Test
    @DisplayName("should create Timestamp representing now")
    void shouldCreateNow() {
        Instant before = Instant.now();
        Timestamp timestamp = Timestamp.now();
        Instant after = Instant.now();

        assertThat(timestamp.value()).isAfterOrEqualTo(before);
        assertThat(timestamp.value()).isBeforeOrEqualTo(after);
    }

    @Test
    @DisplayName("should throw ValidationException for null Instant")
    void shouldThrowForNullInstant() {
        assertThatThrownBy(() -> Timestamp.of(null))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Timestamp cannot be null");
    }

    @Test
    @DisplayName("should correctly determine isBefore")
    void shouldDetermineIsBefore() {
        Timestamp earlier = Timestamp.of(Instant.parse("2026-01-01T00:00:00Z"));
        Timestamp later = Timestamp.of(Instant.parse("2026-06-01T00:00:00Z"));

        assertThat(earlier.isBefore(later)).isTrue();
        assertThat(later.isBefore(earlier)).isFalse();
    }

    @Test
    @DisplayName("should correctly determine isAfter")
    void shouldDetermineIsAfter() {
        Timestamp earlier = Timestamp.of(Instant.parse("2026-01-01T00:00:00Z"));
        Timestamp later = Timestamp.of(Instant.parse("2026-06-01T00:00:00Z"));

        assertThat(later.isAfter(earlier)).isTrue();
        assertThat(earlier.isAfter(later)).isFalse();
    }

    @Test
    @DisplayName("should implement value-based equality")
    void shouldImplementValueBasedEquality() {
        Instant instant = Instant.parse("2026-01-15T10:00:00Z");
        Timestamp ts1 = Timestamp.of(instant);
        Timestamp ts2 = Timestamp.of(instant);

        assertThat(ts1).isEqualTo(ts2);
        assertThat(ts1.hashCode()).isEqualTo(ts2.hashCode());
    }

    @Test
    @DisplayName("should throw ValidationException when isBefore receives null")
    void shouldThrowForNullIsBeforeArgument() {
        Timestamp timestamp = Timestamp.of(Instant.parse("2026-01-15T10:00:00Z"));
        assertThatThrownBy(() -> timestamp.isBefore(null))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("cannot be null");
    }

    @Test
    @DisplayName("should throw ValidationException when isAfter receives null")
    void shouldThrowForNullIsAfterArgument() {
        Timestamp timestamp = Timestamp.of(Instant.parse("2026-01-15T10:00:00Z"));
        assertThatThrownBy(() -> timestamp.isAfter(null))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("cannot be null");
    }

    @Test
    @DisplayName("should convert to string representation")
    void shouldConvertToString() {
        Instant instant = Instant.parse("2026-01-15T10:00:00Z");
        Timestamp timestamp = Timestamp.of(instant);

        assertThat(timestamp.toString()).isEqualTo(instant.toString());
    }
}
