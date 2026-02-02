package com.worksphere.secretary.integration.infrastructure.google;

import com.google.api.client.util.DateTime;
import com.google.api.services.calendar.model.Event;
import com.google.api.services.calendar.model.EventAttendee;
import com.google.api.services.calendar.model.EventDateTime;
import com.google.api.services.calendar.model.FreeBusyResponse;
import com.google.api.services.calendar.model.TimePeriod;
import com.worksphere.secretary.integration.domain.calendar.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Mapper for converting between Google Calendar API models and domain models.
 */
@Component
public class GoogleCalendarMapper {

    private static final Logger logger = LoggerFactory.getLogger(GoogleCalendarMapper.class);

    public CalendarEvent toDomainEvent(Event googleEvent) {
        if (googleEvent == null) {
            return null;
        }

        TimeSlot timeSlot = extractTimeSlot(googleEvent);
        List<Attendee> attendees = mapAttendees(googleEvent.getAttendees());
        EventStatus status = mapEventStatus(googleEvent.getStatus());

        return new CalendarEvent(
            googleEvent.getId(),
            googleEvent.getSummary() != null ? googleEvent.getSummary() : "Untitled Event",
            googleEvent.getDescription(),
            timeSlot,
            googleEvent.getLocation(),
            attendees,
            status,
            toInstant(googleEvent.getCreated()),
            toInstant(googleEvent.getUpdated()),
            googleEvent.getHtmlLink()
        );
    }

    public Event toGoogleEvent(CreateEventRequest request) {
        Event event = new Event()
            .setSummary(request.summary())
            .setDescription(request.description())
            .setLocation(request.location());

        event.setStart(toEventDateTime(request.startTime()));
        event.setEnd(toEventDateTime(request.endTime()));

        if (!request.attendees().isEmpty()) {
            List<EventAttendee> googleAttendees = request.attendees().stream()
                .map(this::toGoogleAttendee)
                .collect(Collectors.toList());
            event.setAttendees(googleAttendees);
        }

        return event;
    }

    public Event applyUpdates(Event existingEvent, UpdateEventRequest request) {
        request.summary().ifPresent(existingEvent::setSummary);
        request.description().ifPresent(existingEvent::setDescription);
        request.location().ifPresent(existingEvent::setLocation);

        request.startTime().ifPresent(startTime ->
            existingEvent.setStart(toEventDateTime(startTime))
        );

        request.endTime().ifPresent(endTime ->
            existingEvent.setEnd(toEventDateTime(endTime))
        );

        request.attendees().ifPresent(attendees -> {
            List<EventAttendee> googleAttendees = attendees.stream()
                .map(this::toGoogleAttendee)
                .collect(Collectors.toList());
            existingEvent.setAttendees(googleAttendees);
        });

        return existingEvent;
    }

    public AvailabilityResult toAvailabilityResult(
            FreeBusyResponse response,
            String calendarId,
            Instant queryStart,
            Instant queryEnd
    ) {
        List<TimeSlot> busySlots = new ArrayList<>();

        if (response.getCalendars() != null && response.getCalendars().get(calendarId) != null) {
            List<TimePeriod> busyPeriods = response.getCalendars().get(calendarId).getBusy();

            if (busyPeriods != null) {
                busySlots = busyPeriods.stream()
                    .map(this::toTimeSlot)
                    .sorted(Comparator.comparing(TimeSlot::startTime))
                    .collect(Collectors.toList());
            }
        }

        List<TimeSlot> freeSlots = calculateFreeSlots(busySlots, queryStart, queryEnd);

        return new AvailabilityResult(busySlots, freeSlots);
    }

    private List<TimeSlot> calculateFreeSlots(List<TimeSlot> busySlots, Instant queryStart, Instant queryEnd) {
        if (busySlots.isEmpty()) {
            return List.of(new TimeSlot(queryStart, queryEnd));
        }

        List<TimeSlot> freeSlots = new ArrayList<>();
        Instant currentTime = queryStart;

        for (TimeSlot busySlot : busySlots) {
            // Add free slot before the busy period
            if (currentTime.isBefore(busySlot.startTime())) {
                freeSlots.add(new TimeSlot(currentTime, busySlot.startTime()));
            }
            currentTime = busySlot.endTime();
        }

        // Add free slot after the last busy period
        if (currentTime.isBefore(queryEnd)) {
            freeSlots.add(new TimeSlot(currentTime, queryEnd));
        }

        return freeSlots;
    }

    private TimeSlot extractTimeSlot(Event event) {
        Instant start = toInstant(event.getStart());
        Instant end = toInstant(event.getEnd());

        if (start == null || end == null) {
            throw new IllegalArgumentException("Event must have both start and end times");
        }

        return new TimeSlot(start, end);
    }

    private TimeSlot toTimeSlot(TimePeriod period) {
        return new TimeSlot(
            toInstant(period.getStart()),
            toInstant(period.getEnd())
        );
    }

    private List<Attendee> mapAttendees(List<EventAttendee> googleAttendees) {
        if (googleAttendees == null || googleAttendees.isEmpty()) {
            return List.of();
        }

        return googleAttendees.stream()
            .map(this::toDomainAttendee)
            .collect(Collectors.toList());
    }

    private Attendee toDomainAttendee(EventAttendee googleAttendee) {
        AttendeeStatus status = mapAttendeeStatus(googleAttendee.getResponseStatus());
        boolean isOrganizer = Boolean.TRUE.equals(googleAttendee.getOrganizer());

        return new Attendee(
            googleAttendee.getEmail(),
            googleAttendee.getDisplayName(),
            status,
            isOrganizer
        );
    }

    private EventAttendee toGoogleAttendee(Attendee attendee) {
        return new EventAttendee()
            .setEmail(attendee.email())
            .setDisplayName(attendee.displayName());
    }

    private EventStatus mapEventStatus(String googleStatus) {
        if (googleStatus == null) {
            return EventStatus.CONFIRMED;
        }

        return switch (googleStatus.toLowerCase()) {
            case "confirmed" -> EventStatus.CONFIRMED;
            case "tentative" -> EventStatus.TENTATIVE;
            case "cancelled" -> EventStatus.CANCELLED;
            default -> {
                logger.warn("Unknown Google event status: {}, defaulting to CONFIRMED", googleStatus);
                yield EventStatus.CONFIRMED;
            }
        };
    }

    private AttendeeStatus mapAttendeeStatus(String googleStatus) {
        if (googleStatus == null) {
            return AttendeeStatus.NEEDS_ACTION;
        }

        return switch (googleStatus.toLowerCase()) {
            case "needsaction" -> AttendeeStatus.NEEDS_ACTION;
            case "accepted" -> AttendeeStatus.ACCEPTED;
            case "declined" -> AttendeeStatus.DECLINED;
            case "tentative" -> AttendeeStatus.TENTATIVE;
            default -> {
                logger.warn("Unknown Google attendee status: {}, defaulting to NEEDS_ACTION", googleStatus);
                yield AttendeeStatus.NEEDS_ACTION;
            }
        };
    }

    private Instant toInstant(EventDateTime eventDateTime) {
        if (eventDateTime == null) {
            return null;
        }

        DateTime dateTime = eventDateTime.getDateTime() != null
            ? eventDateTime.getDateTime()
            : eventDateTime.getDate();

        return dateTime != null ? Instant.ofEpochMilli(dateTime.getValue()) : null;
    }

    private Instant toInstant(DateTime dateTime) {
        return dateTime != null ? Instant.ofEpochMilli(dateTime.getValue()) : null;
    }

    private EventDateTime toEventDateTime(Instant instant) {
        return new EventDateTime()
            .setDateTime(new DateTime(instant.toEpochMilli()))
            .setTimeZone("UTC");
    }
}
