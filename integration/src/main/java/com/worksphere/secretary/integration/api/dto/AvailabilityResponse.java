package com.worksphere.secretary.integration.api.dto;

import java.util.List;

public record AvailabilityResponse(
    List<TimeSlotDto> busySlots,
    List<TimeSlotDto> freeSlots,
    List<TimeSlotDto> availableSlots
) {}
