package com.worksphere.secretary.integration.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.List;

public record CreateEventDto(
    @NotBlank(message = "summary is required")
    String summary,

    String description,

    @NotNull(message = "startTime is required")
    Instant startTime,

    @NotNull(message = "endTime is required")
    Instant endTime,

    String location,

    List<AttendeeDto> attendees
) {}
