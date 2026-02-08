package com.worksphere.secretary.integration.domain.calendar;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class EventStatusTest {

    @Test
    @DisplayName("should have all required status values")
    void shouldHaveAllRequiredStatuses() {
        assertThat(EventStatus.values()).containsExactlyInAnyOrder(
                EventStatus.CONFIRMED,
                EventStatus.TENTATIVE,
                EventStatus.CANCELLED
        );
    }
}
