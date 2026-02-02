package com.worksphere.secretary.integration.api.dto;

import java.time.Instant;
import java.util.List;

public record UpdateEventDto(
    String summary,
    String description,
    Instant startTime,
    Instant endTime,
    String location,
    List<AttendeeDto> attendees
) {}
