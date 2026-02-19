package com.worksphere.secretary.tenant.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.worksphere.secretary.domain.core.ValueObject;

/**
 * Value Object representing calendar integration configuration.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public final class CalendarIntegration implements ValueObject {

    public enum Provider {
        GOOGLE_CALENDAR,
        MICROSOFT_365,
        NONE
    }

    private final Provider provider;
    private final String calendarId;
    private final String refreshToken;
    private final boolean enabled;

    @JsonCreator
    public CalendarIntegration(
            @JsonProperty("provider") Provider provider,
            @JsonProperty("calendarId") String calendarId,
            @JsonProperty("refreshToken") String refreshToken,
            @JsonProperty("enabled") boolean enabled) {
        this.provider = provider;
        this.calendarId = calendarId;
        this.refreshToken = refreshToken;
        this.enabled = enabled;
    }

    public static CalendarIntegration none() {
        return new CalendarIntegration(Provider.NONE, null, null, false);
    }

    public static CalendarIntegration googleCalendar(String calendarId, String refreshToken) {
        return new CalendarIntegration(Provider.GOOGLE_CALENDAR, calendarId, refreshToken, true);
    }

    public static CalendarIntegration microsoft365(String calendarId, String refreshToken) {
        return new CalendarIntegration(Provider.MICROSOFT_365, calendarId, refreshToken, true);
    }

    public Provider getProvider() {
        return provider;
    }

    public String getCalendarId() {
        return calendarId;
    }

    public String getRefreshToken() {
        return refreshToken;
    }

    public boolean isEnabled() {
        return enabled;
    }

    @JsonIgnore
    public boolean isConfigured() {
        return enabled && provider != Provider.NONE && calendarId != null;
    }

    @Override
    public String toString() {
        return "CalendarIntegration[" +
                "provider=" + provider +
                ", calendarId='" + calendarId + "'" +
                ", refreshToken='" + (refreshToken != null ? "***" : "null") + "'" +
                ", enabled=" + enabled +
                ']';
    }
}
