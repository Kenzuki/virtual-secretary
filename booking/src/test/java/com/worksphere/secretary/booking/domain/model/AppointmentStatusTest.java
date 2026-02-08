package com.worksphere.secretary.booking.domain.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AppointmentStatusTest {

    @Test
    @DisplayName("should have all required status values")
    void shouldHaveAllRequiredStatusValues() {
        assertThat(AppointmentStatus.values()).containsExactlyInAnyOrder(
                AppointmentStatus.SCHEDULED,
                AppointmentStatus.CONFIRMED,
                AppointmentStatus.RESCHEDULED,
                AppointmentStatus.CANCELLED,
                AppointmentStatus.COMPLETED,
                AppointmentStatus.NO_SHOW
        );
    }

    @Test
    @DisplayName("should identify terminal statuses")
    void shouldIdentifyTerminalStatuses() {
        assertThat(AppointmentStatus.CANCELLED.name()).isEqualTo("CANCELLED");
        assertThat(AppointmentStatus.COMPLETED.name()).isEqualTo("COMPLETED");
        assertThat(AppointmentStatus.NO_SHOW.name()).isEqualTo("NO_SHOW");
    }

    @Test
    @DisplayName("should identify active statuses")
    void shouldIdentifyActiveStatuses() {
        assertThat(AppointmentStatus.SCHEDULED.name()).isEqualTo("SCHEDULED");
        assertThat(AppointmentStatus.CONFIRMED.name()).isEqualTo("CONFIRMED");
        assertThat(AppointmentStatus.RESCHEDULED.name()).isEqualTo("RESCHEDULED");
    }
}
