package com.worksphere.secretary.integration.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for Google Calendar API integration.
 */
@ConfigurationProperties(prefix = "integration.google.calendar")
public record GoogleCalendarProperties(
    String defaultCalendarId,
    Integer maxResultsPerPage,
    Integer requestTimeoutSeconds
) {
    public GoogleCalendarProperties {
        if (defaultCalendarId == null || defaultCalendarId.isBlank()) {
            defaultCalendarId = "primary";
        }
        if (maxResultsPerPage == null || maxResultsPerPage <= 0) {
            maxResultsPerPage = 250;
        }
        if (requestTimeoutSeconds == null || requestTimeoutSeconds <= 0) {
            requestTimeoutSeconds = 30;
        }
    }
}
