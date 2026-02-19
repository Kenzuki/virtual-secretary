package com.worksphere.secretary.tenant.api.dto;

import com.worksphere.secretary.tenant.domain.CalendarIntegration;
import org.jspecify.annotations.NonNull;

/**
 * DTO for calendar integration configuration.
 */
public record CalendarIntegrationDto(
        CalendarIntegration.Provider provider,
        String calendarId,
        String refreshToken,
        boolean enabled
) {
    @Override
    public @NonNull String toString() {
        return "CalendarIntegrationDto[" +
                "provider=" + provider +
                ", calendarId='" + calendarId + "'" +
                ", refreshToken='" + (refreshToken != null ? "***" : "null") + "'" +
                ", enabled=" + enabled +
                ']';
    }
}