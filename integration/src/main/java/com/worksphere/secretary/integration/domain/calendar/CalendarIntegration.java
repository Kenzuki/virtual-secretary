package com.worksphere.secretary.integration.domain.calendar;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.integration.domain.CalendarProvider;

import java.time.Instant;
import java.util.List;

public interface CalendarIntegration {

    CalendarProvider providerType();

    Result<AvailabilityResult> checkAvailability(
            TenantId tenantId,
            Instant startTime,
            Instant endTime
    );

    Result<CalendarEvent> createEvent(
            TenantId tenantId,
            CreateEventRequest request
    );

    Result<CalendarEvent> updateEvent(
            TenantId tenantId,
            String eventId,
            UpdateEventRequest request
    );

    Result<Void> deleteEvent(
            TenantId tenantId,
            String eventId
    );

    Result<CalendarEvent> getEvent(
            TenantId tenantId,
            String eventId
    );

    Result<List<CalendarEvent>> listEvents(
            TenantId tenantId,
            Instant startTime,
            Instant endTime
    );
}
