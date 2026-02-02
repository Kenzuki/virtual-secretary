package com.worksphere.secretary.integration.domain.calendar;

import java.time.Instant;
import java.util.Objects;

/**
 * Value object encapsulating parameters for availability queries.
 * Represents a request to find available booking slots within a time range
 * for a service with specific duration.
 */
public record AvailabilityQuery(
    Instant startTime,
    Instant endTime,
    int serviceDurationMinutes,
    Integer slotIntervalMinutes
) {
    public AvailabilityQuery {
        Objects.requireNonNull(startTime, "startTime is required");
        Objects.requireNonNull(endTime, "endTime is required");

        if (!endTime.isAfter(startTime)) {
            throw new IllegalArgumentException("endTime must be after startTime");
        }
        if (serviceDurationMinutes <= 0) {
            throw new IllegalArgumentException("serviceDurationMinutes must be positive");
        }
        if (slotIntervalMinutes != null && slotIntervalMinutes <= 0) {
            throw new IllegalArgumentException("slotIntervalMinutes must be positive");
        }
    }

    /**
     * Creates an availability query with tenant default slot interval.
     *
     * @param startTime start of the time range
     * @param endTime end of the time range
     * @param serviceDurationMinutes duration of the service in minutes
     * @return availability query with null slot interval (to be resolved from tenant config)
     */
    public static AvailabilityQuery of(
        Instant startTime,
        Instant endTime,
        int serviceDurationMinutes
    ) {
        return new AvailabilityQuery(
            startTime,
            endTime,
            serviceDurationMinutes,
            null
        );
    }

    /**
     * Creates an availability query with explicit slot interval.
     *
     * @param startTime start of the time range
     * @param endTime end of the time range
     * @param serviceDurationMinutes duration of the service in minutes
     * @param slotIntervalMinutes interval between slot start times
     * @return availability query with specified slot interval
     */
    public static AvailabilityQuery withInterval(
        Instant startTime,
        Instant endTime,
        int serviceDurationMinutes,
        int slotIntervalMinutes
    ) {
        return new AvailabilityQuery(
            startTime,
            endTime,
            serviceDurationMinutes,
            slotIntervalMinutes
        );
    }
}
