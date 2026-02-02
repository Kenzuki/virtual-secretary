package com.worksphere.secretary.integration.api.dto;

import java.time.Instant;
import java.util.List;

public record CalendarEventResponse(
    String id,
    String summary,
    String description,
    TimeSlotDto timeSlot,
    String location,
    List<AttendeeDto> attendees,
    String status,
    Instant created,
    Instant updated,
    String htmlLink
) {}
