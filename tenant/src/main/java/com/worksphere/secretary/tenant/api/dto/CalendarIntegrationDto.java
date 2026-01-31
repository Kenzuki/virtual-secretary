package com.worksphere.secretary.tenant.api.dto;

import com.worksphere.secretary.tenant.domain.CalendarIntegration;

/**
 * DTO for calendar integration configuration.
 */
public record CalendarIntegrationDto(
        CalendarIntegration.Provider provider,
        String calendarId,
        String refreshToken,
        boolean enabled
) {
}