package com.worksphere.secretary.integration.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CalendarProviderTest {

    @Test
    @DisplayName("should have all required provider values")
    void shouldHaveAllRequiredProviders() {
        assertThat(CalendarProvider.values()).containsExactlyInAnyOrder(
                CalendarProvider.GOOGLE_CALENDAR,
                CalendarProvider.MICROSOFT_365,
                CalendarProvider.OUTLOOK
        );
    }
}
