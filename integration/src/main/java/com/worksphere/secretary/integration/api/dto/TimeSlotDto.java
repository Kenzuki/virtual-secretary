package com.worksphere.secretary.integration.api.dto;

import jakarta.validation.constraints.NotNull;

import java.time.Instant;

public record TimeSlotDto(
    @NotNull(message = "startTime is required")
    Instant startTime,

    @NotNull(message = "endTime is required")
    Instant endTime
) {}
