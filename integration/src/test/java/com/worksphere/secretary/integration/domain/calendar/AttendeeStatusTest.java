package com.worksphere.secretary.integration.domain.calendar;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AttendeeStatusTest {

    @Test
    @DisplayName("should have all required status values")
    void shouldHaveAllRequiredStatuses() {
        assertThat(AttendeeStatus.values()).containsExactlyInAnyOrder(
                AttendeeStatus.NEEDS_ACTION,
                AttendeeStatus.ACCEPTED,
                AttendeeStatus.DECLINED,
                AttendeeStatus.TENTATIVE
        );
    }
}
