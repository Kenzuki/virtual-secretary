package com.worksphere.secretary.tenant.api.dto;

import com.worksphere.secretary.tenant.domain.CalendarIntegration;

/**
 * Response DTO for calendar integration. Omits refreshToken — credential is write-only.
 */
public record CalendarIntegrationResponse(
        CalendarIntegration.Provider provider,
        String calendarId,
        boolean enabled
) {}
