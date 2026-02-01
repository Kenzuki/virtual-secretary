package com.worksphere.secretary.integration.api.dto;

import com.worksphere.secretary.integration.domain.CalendarProvider;

/**
 * Response indicating OAuth connection status.
 */
public record OAuthStatusResponse(
    CalendarProvider provider,
    boolean connected,
    String scope
) {}
