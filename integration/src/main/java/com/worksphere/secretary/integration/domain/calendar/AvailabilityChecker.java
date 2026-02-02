package com.worksphere.secretary.integration.domain.calendar;

import com.worksphere.secretary.tenant.domain.BusinessHours;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Domain service for calculating available booking slots.
 * Generates time slots considering business hours, service duration,
 * and conflicts with existing calendar events.
 */
public class AvailabilityChecker {

    /**
     * Generates available booking slots for a specific service duration.
     *
     * @param availabilityResult busy/free slots from calendar
     * @param businessHours list of business hours per day of week
     * @param serviceDurationMinutes duration of the service
     * @param slotIntervalMinutes interval between slot start times (e.g., 30)
     * @param queryStart start of the time range
     * @param queryEnd end of the time range
     * @param timezone timezone for business hours calculation
     * @return list of available TimeSlots
     */
    public static List<TimeSlot> findAvailableSlots(
        AvailabilityResult availabilityResult,
        List<BusinessHours> businessHours,
        int serviceDurationMinutes,
        int slotIntervalMinutes,
        Instant queryStart,
        Instant queryEnd,
        ZoneId timezone
    ) {
        if (availabilityResult == null) {
            throw new IllegalArgumentException("availabilityResult is required");
        }
        if (businessHours == null || businessHours.isEmpty()) {
            throw new IllegalArgumentException("businessHours is required");
        }
        if (serviceDurationMinutes <= 0) {
            throw new IllegalArgumentException("serviceDurationMinutes must be positive");
        }
        if (slotIntervalMinutes <= 0) {
            throw new IllegalArgumentException("slotIntervalMinutes must be positive");
        }
        if (queryStart == null || queryEnd == null) {
            throw new IllegalArgumentException("queryStart and queryEnd are required");
        }
        if (!queryEnd.isAfter(queryStart)) {
            throw new IllegalArgumentException("queryEnd must be after queryStart");
        }
        if (timezone == null) {
            throw new IllegalArgumentException("timezone is required");
        }

        // Create a map of business hours by day of week for quick lookup
        Map<DayOfWeek, BusinessHours> businessHoursMap = businessHours.stream()
            .collect(Collectors.toMap(BusinessHours::getDayOfWeek, bh -> bh));

        List<TimeSlot> candidateSlots = generateCandidateSlots(
            queryStart,
            queryEnd,
            businessHoursMap,
            serviceDurationMinutes,
            slotIntervalMinutes,
            timezone
        );

        return filterConflictingSlots(candidateSlots, availabilityResult.busySlots());
    }

    /**
     * Generates candidate slots within business hours.
     */
    private static List<TimeSlot> generateCandidateSlots(
        Instant queryStart,
        Instant queryEnd,
        Map<DayOfWeek, BusinessHours> businessHoursMap,
        int serviceDurationMinutes,
        int slotIntervalMinutes,
        ZoneId timezone
    ) {
        List<TimeSlot> slots = new ArrayList<>();

        LocalDate startDate = queryStart.atZone(timezone).toLocalDate();
        LocalDate endDate = queryEnd.atZone(timezone).toLocalDate();

        // Iterate through each day in the range
        for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
            DayOfWeek dayOfWeek = date.getDayOfWeek();
            BusinessHours hours = businessHoursMap.get(dayOfWeek);

            if (hours == null || hours.isClosed()) {
                continue;
            }

            // Calculate business hours for this day in the timezone
            ZonedDateTime openDateTime = ZonedDateTime.of(date, hours.getOpenTime(), timezone);
            ZonedDateTime closeDateTime = ZonedDateTime.of(date, hours.getCloseTime(), timezone);

            Instant openInstant = openDateTime.toInstant();
            Instant closeInstant = closeDateTime.toInstant();

            // Adjust for query boundaries
            Instant dayStart = openInstant.isBefore(queryStart) ? queryStart : openInstant;
            Instant dayEnd = closeInstant.isAfter(queryEnd) ? queryEnd : closeInstant;

            if (!dayStart.isBefore(dayEnd)) {
                continue;
            }

            // Generate slots for this day
            slots.addAll(generateSlotsForDay(
                dayStart,
                dayEnd,
                closeInstant,
                serviceDurationMinutes,
                slotIntervalMinutes
            ));
        }

        return slots;
    }

    /**
     * Generates slots for a single day.
     */
    private static List<TimeSlot> generateSlotsForDay(
        Instant dayStart,
        Instant dayEnd,
        Instant closeInstant,
        int serviceDurationMinutes,
        int slotIntervalMinutes
    ) {
        List<TimeSlot> slots = new ArrayList<>();
        Instant currentSlotStart = dayStart;

        while (currentSlotStart.isBefore(dayEnd)) {
            Instant slotEnd = currentSlotStart.plus(serviceDurationMinutes, ChronoUnit.MINUTES);

            // Check if slot fits within business hours (must end before close time)
            if (slotEnd.isAfter(closeInstant)) {
                break;
            }

            // Check if slot fits within the query range
            if (slotEnd.isAfter(dayEnd)) {
                break;
            }

            slots.add(new TimeSlot(currentSlotStart, slotEnd));
            currentSlotStart = currentSlotStart.plus(slotIntervalMinutes, ChronoUnit.MINUTES);
        }

        return slots;
    }

    /**
     * Filters out slots that conflict with busy slots.
     */
    private static List<TimeSlot> filterConflictingSlots(
        List<TimeSlot> candidateSlots,
        List<TimeSlot> busySlots
    ) {
        if (busySlots == null || busySlots.isEmpty()) {
            return new ArrayList<>(candidateSlots);
        }

        return candidateSlots.stream()
            .filter(slot -> busySlots.stream().noneMatch(busy -> busy.overlaps(slot)))
            .toList();
    }
}
