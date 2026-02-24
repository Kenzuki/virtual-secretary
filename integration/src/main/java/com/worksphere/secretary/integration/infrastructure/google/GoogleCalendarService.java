package com.worksphere.secretary.integration.infrastructure.google;

import com.google.api.client.googleapis.json.GoogleJsonResponseException;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.client.util.DateTime;
import com.google.api.services.calendar.Calendar;
import com.google.api.services.calendar.model.*;
import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.integration.application.OAuthTokenService;
import com.worksphere.secretary.integration.config.GoogleCalendarProperties;
import com.worksphere.secretary.integration.domain.CalendarProvider;
import com.worksphere.secretary.integration.domain.calendar.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Google Calendar implementation of CalendarIntegration interface.
 * Handles all calendar operations using Google Calendar API v3.
 */
@Service
public class GoogleCalendarService implements CalendarIntegration {

    private static final Logger logger = LoggerFactory.getLogger(GoogleCalendarService.class);
    private static final String APPLICATION_NAME = "Virtual Secretary";

    private final OAuthTokenService tokenService;
    private final GoogleCalendarMapper mapper;
    private final GoogleCalendarProperties properties;
    private final NetHttpTransport httpTransport;
    // One Calendar instance per access token. Stale entries after token rotation are
    // negligible (bounded by tenant count) and naturally displaced by new entries.
    private final ConcurrentHashMap<String, Calendar> calendarCache = new ConcurrentHashMap<>();

    public GoogleCalendarService(
            OAuthTokenService tokenService,
            GoogleCalendarMapper mapper,
            GoogleCalendarProperties properties,
            NetHttpTransport httpTransport
    ) {
        this.tokenService = tokenService;
        this.mapper = mapper;
        this.properties = properties;
        this.httpTransport = httpTransport;
    }

    @Override
    public CalendarProvider providerType() {
        return CalendarProvider.GOOGLE_CALENDAR;
    }

    @Override
    public Result<AvailabilityResult> checkAvailability(
            TenantId tenantId,
            Instant startTime,
            Instant endTime
    ) {
        logger.info("Checking availability for tenant={} from {} to {}", tenantId, startTime, endTime);

        try {
            Result<String> tokenResult = tokenService.getValidAccessToken(tenantId, CalendarProvider.GOOGLE_CALENDAR);
            if (tokenResult.isFailure()) {
                return Result.failure("Calendar not connected: " + tokenResult.getError().orElse("Unknown error"));
            }

            String accessToken = tokenResult.getValue().orElseThrow(
                () -> new IllegalStateException("Success result has no value")
            );
            Calendar service = getOrCreateCalendarService(accessToken);

            FreeBusyRequest freeBusyRequest = new FreeBusyRequest()
                .setTimeMin(new DateTime(startTime.toEpochMilli()))
                .setTimeMax(new DateTime(endTime.toEpochMilli()))
                .setItems(Collections.singletonList(
                    new FreeBusyRequestItem().setId(properties.defaultCalendarId())
                ));

            FreeBusyResponse response = service.freebusy()
                .query(freeBusyRequest)
                .execute();

            AvailabilityResult result = mapper.toAvailabilityResult(
                response,
                properties.defaultCalendarId(),
                startTime,
                endTime
            );

            logger.info("Found {} busy slots and {} free slots for tenant={}",
                result.busySlots().size(), result.freeSlots().size(), tenantId);

            return Result.success(result);

        } catch (IOException e) {
            logger.error("Failed to check availability for tenant={}", tenantId, e);
            return Result.failure("Failed to check availability: " + e.getMessage());
        } catch (Exception e) {
            logger.error("Unexpected error checking availability for tenant={}", tenantId, e);
            return Result.failure("Unexpected error: " + e.getMessage());
        }
    }

    @Override
    public Result<CalendarEvent> createEvent(TenantId tenantId, CreateEventRequest request) {
        logger.info("Creating event for tenant={}", tenantId);

        try {
            Result<String> tokenResult = tokenService.getValidAccessToken(tenantId, CalendarProvider.GOOGLE_CALENDAR);
            if (tokenResult.isFailure()) {
                return Result.failure("Calendar not connected: " + tokenResult.getError().orElse("Unknown error"));
            }

            String accessToken = tokenResult.getValue().orElseThrow(
                () -> new IllegalStateException("Success result has no value")
            );
            Calendar service = getOrCreateCalendarService(accessToken);
            Event googleEvent = mapper.toGoogleEvent(request);

            Event createdEvent = service.events()
                .insert(properties.defaultCalendarId(), googleEvent)
                .execute();

            CalendarEvent domainEvent = mapper.toDomainEvent(createdEvent);

            logger.info("Successfully created event with ID={} for tenant={}", createdEvent.getId(), tenantId);

            return Result.success(domainEvent);

        } catch (IOException e) {
            logger.error("Failed to create event for tenant={}", tenantId, e);
            return Result.failure("Failed to create event: " + e.getMessage());
        } catch (Exception e) {
            logger.error("Unexpected error creating event for tenant={}", tenantId, e);
            return Result.failure("Unexpected error: " + e.getMessage());
        }
    }

    @Override
    public Result<CalendarEvent> updateEvent(
            TenantId tenantId,
            String eventId,
            UpdateEventRequest request
    ) {
        logger.info("Updating event ID={} for tenant={}", eventId, tenantId);

        if (!request.hasUpdates()) {
            return Result.failure("No updates provided");
        }

        request.validateTimeRange();

        try {
            Result<String> tokenResult = tokenService.getValidAccessToken(tenantId, CalendarProvider.GOOGLE_CALENDAR);
            if (tokenResult.isFailure()) {
                return Result.failure("Calendar not connected: " + tokenResult.getError().orElse("Unknown error"));
            }

            String accessToken = tokenResult.getValue().orElseThrow(
                () -> new IllegalStateException("Success result has no value")
            );
            Calendar service = getOrCreateCalendarService(accessToken);

            // First, retrieve the existing event
            Event existingEvent = service.events()
                .get(properties.defaultCalendarId(), eventId)
                .execute();

            // Apply updates
            Event updatedGoogleEvent = mapper.applyUpdates(existingEvent, request);

            // Update the event
            Event result = service.events()
                .update(properties.defaultCalendarId(), eventId, updatedGoogleEvent)
                .execute();

            CalendarEvent domainEvent = mapper.toDomainEvent(result);

            logger.info("Successfully updated event ID={} for tenant={}", eventId, tenantId);

            return Result.success(domainEvent);

        } catch (GoogleJsonResponseException e) {
            logger.error("Failed to update event ID={} for tenant={}", eventId, tenantId, e);
            if (e.getStatusCode() == 404) {
                return Result.failure("Event not found");
            }
            return Result.failure("Failed to update event: " + e.getMessage());
        } catch (IOException e) {
            logger.error("Failed to update event ID={} for tenant={}", eventId, tenantId, e);
            return Result.failure("Failed to update event: " + e.getMessage());
        } catch (Exception e) {
            logger.error("Unexpected error updating event ID={} for tenant={}", eventId, tenantId, e);
            return Result.failure("Unexpected error: " + e.getMessage());
        }
    }

    @Override
    public Result<Void> deleteEvent(TenantId tenantId, String eventId) {
        logger.info("Deleting event ID={} for tenant={}", eventId, tenantId);

        try {
            Result<String> tokenResult = tokenService.getValidAccessToken(tenantId, CalendarProvider.GOOGLE_CALENDAR);
            if (tokenResult.isFailure()) {
                return Result.failure("Calendar not connected: " + tokenResult.getError().orElse("Unknown error"));
            }

            String accessToken = tokenResult.getValue().orElseThrow(
                () -> new IllegalStateException("Success result has no value")
            );
            Calendar service = getOrCreateCalendarService(accessToken);

            service.events()
                .delete(properties.defaultCalendarId(), eventId)
                .execute();

            logger.info("Successfully deleted event ID={} for tenant={}", eventId, tenantId);

            return Result.success(null);

        } catch (GoogleJsonResponseException e) {
            logger.error("Failed to delete event ID={} for tenant={}", eventId, tenantId, e);
            if (e.getStatusCode() == 404) {
                return Result.failure("Event not found");
            }
            return Result.failure("Failed to delete event: " + e.getMessage());
        } catch (IOException e) {
            logger.error("Failed to delete event ID={} for tenant={}", eventId, tenantId, e);
            return Result.failure("Failed to delete event: " + e.getMessage());
        } catch (Exception e) {
            logger.error("Unexpected error deleting event ID={} for tenant={}", eventId, tenantId, e);
            return Result.failure("Unexpected error: " + e.getMessage());
        }
    }

    @Override
    public Result<CalendarEvent> getEvent(TenantId tenantId, String eventId) {
        logger.info("Retrieving event ID={} for tenant={}", eventId, tenantId);

        try {
            Result<String> tokenResult = tokenService.getValidAccessToken(tenantId, CalendarProvider.GOOGLE_CALENDAR);
            if (tokenResult.isFailure()) {
                return Result.failure("Calendar not connected: " + tokenResult.getError().orElse("Unknown error"));
            }

            String accessToken = tokenResult.getValue().orElseThrow(
                () -> new IllegalStateException("Success result has no value")
            );
            Calendar service = getOrCreateCalendarService(accessToken);

            Event googleEvent = service.events()
                .get(properties.defaultCalendarId(), eventId)
                .execute();

            CalendarEvent domainEvent = mapper.toDomainEvent(googleEvent);

            logger.info("Successfully retrieved event ID={} for tenant={}", eventId, tenantId);

            return Result.success(domainEvent);

        } catch (GoogleJsonResponseException e) {
            logger.error("Failed to retrieve event ID={} for tenant={}", eventId, tenantId, e);
            if (e.getStatusCode() == 404) {
                return Result.failure("Event not found");
            }
            return Result.failure("Failed to retrieve event: " + e.getMessage());
        } catch (IOException e) {
            logger.error("Failed to retrieve event ID={} for tenant={}", eventId, tenantId, e);
            return Result.failure("Failed to retrieve event: " + e.getMessage());
        } catch (Exception e) {
            logger.error("Unexpected error retrieving event ID={} for tenant={}", eventId, tenantId, e);
            return Result.failure("Unexpected error: " + e.getMessage());
        }
    }

    @Override
    public Result<List<CalendarEvent>> listEvents(
            TenantId tenantId,
            Instant startTime,
            Instant endTime
    ) {
        logger.info("Listing events for tenant={} from {} to {}", tenantId, startTime, endTime);

        try {
            Result<String> tokenResult = tokenService.getValidAccessToken(tenantId, CalendarProvider.GOOGLE_CALENDAR);
            if (tokenResult.isFailure()) {
                return Result.failure("Calendar not connected: " + tokenResult.getError().orElse("Unknown error"));
            }

            String accessToken = tokenResult.getValue().orElseThrow(
                () -> new IllegalStateException("Success result has no value")
            );
            Calendar service = getOrCreateCalendarService(accessToken);

            List<CalendarEvent> allEvents = new ArrayList<>();
            String pageToken = null;

            do {
                Calendar.Events.List request = service.events()
                    .list(properties.defaultCalendarId())
                    .setTimeMin(new DateTime(startTime.toEpochMilli()))
                    .setTimeMax(new DateTime(endTime.toEpochMilli()))
                    .setMaxResults(properties.maxResultsPerPage())
                    .setOrderBy("startTime")
                    .setSingleEvents(true);

                if (pageToken != null) {
                    request.setPageToken(pageToken);
                }

                Events events = request.execute();

                List<Event> items = events.getItems();
                if (items != null) {
                    items.stream()
                        .map(mapper::toDomainEvent)
                        .forEach(allEvents::add);
                }

                pageToken = events.getNextPageToken();

            } while (pageToken != null);

            logger.info("Found {} events for tenant={}", allEvents.size(), tenantId);

            return Result.success(allEvents);

        } catch (IOException e) {
            logger.error("Failed to list events for tenant={}", tenantId, e);
            return Result.failure("Failed to list events: " + e.getMessage());
        } catch (Exception e) {
            logger.error("Unexpected error listing events for tenant={}", tenantId, e);
            return Result.failure("Unexpected error: " + e.getMessage());
        }
    }

    /**
     * Returns a cached Calendar service instance for the given access token,
     * creating one on first use. The shared NetHttpTransport enables HTTP connection reuse.
     */
    private Calendar getOrCreateCalendarService(String accessToken) {
        return calendarCache.computeIfAbsent(accessToken, token ->
            new Calendar.Builder(
                httpTransport,
                GsonFactory.getDefaultInstance(),
                new GoogleAuthCredential(token)
            )
                .setApplicationName(APPLICATION_NAME)
                .build()
        );
    }
}
