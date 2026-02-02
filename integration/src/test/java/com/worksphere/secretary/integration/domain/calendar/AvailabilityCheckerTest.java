package com.worksphere.secretary.integration.domain.calendar;

import com.worksphere.secretary.tenant.domain.BusinessHours;
import org.junit.jupiter.api.Test;

import java.time.*;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AvailabilityCheckerTest {

    private static final ZoneId TIMEZONE = ZoneId.of("Europe/Warsaw");
    private static final UUID TENANT_ID = UUID.randomUUID();

    @Test
    void shouldGenerateSlotsWithinBusinessHours() {
        // Given: Business hours Monday 9:00-17:00
        List<BusinessHours> businessHours = List.of(
            new BusinessHours(TENANT_ID, DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(17, 0))
        );

        // Monday 2026-02-02
        Instant queryStart = ZonedDateTime.of(
            LocalDate.of(2026, 2, 2),
            LocalTime.of(0, 0),
            TIMEZONE
        ).toInstant();
        Instant queryEnd = ZonedDateTime.of(
            LocalDate.of(2026, 2, 2),
            LocalTime.of(23, 59),
            TIMEZONE
        ).toInstant();

        AvailabilityResult availabilityResult = new AvailabilityResult(List.of(), List.of());

        // When: Generate 60-minute slots every 30 minutes
        List<TimeSlot> slots = AvailabilityChecker.findAvailableSlots(
            availabilityResult,
            businessHours,
            60,
            30,
            queryStart,
            queryEnd,
            TIMEZONE
        );

        // Then: Should generate slots from 9:00 to 16:00 (last slot ending at 17:00)
        assertFalse(slots.isEmpty());

        // First slot should start at 9:00
        ZonedDateTime firstSlotStart = slots.getFirst().startTime().atZone(TIMEZONE);
        assertEquals(9, firstSlotStart.getHour());
        assertEquals(0, firstSlotStart.getMinute());

        // Last slot should start at 16:00 (ends at 17:00)
        ZonedDateTime lastSlotStart = slots.getLast().startTime().atZone(TIMEZONE);
        assertEquals(16, lastSlotStart.getHour());

        // All slots should be 60 minutes long
        slots.forEach(slot ->
            assertEquals(60, slot.duration().toMinutes())
        );
    }

    @Test
    void shouldFilterSlotsOutsideBusinessHours() {
        // Given: Business hours Monday 9:00-12:00 (short day)
        List<BusinessHours> businessHours = List.of(
            new BusinessHours(TENANT_ID, DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(12, 0))
        );

        // Monday 2026-02-02
        Instant queryStart = ZonedDateTime.of(
            LocalDate.of(2026, 2, 2),
            LocalTime.of(0, 0),
            TIMEZONE
        ).toInstant();
        Instant queryEnd = ZonedDateTime.of(
            LocalDate.of(2026, 2, 2),
            LocalTime.of(23, 59),
            TIMEZONE
        ).toInstant();

        AvailabilityResult availabilityResult = new AvailabilityResult(List.of(), List.of());

        // When: Generate 60-minute slots every 30 minutes
        List<TimeSlot> slots = AvailabilityChecker.findAvailableSlots(
            availabilityResult,
            businessHours,
            60,
            30,
            queryStart,
            queryEnd,
            TIMEZONE
        );

        // Then: Should only have slots ending at or before 12:00
        // 9:00-10:00, 9:30-10:30, 10:00-11:00, 10:30-11:30, 11:00-12:00
        assertEquals(5, slots.size());

        // No slot should end after 12:00
        slots.forEach(slot -> {
            ZonedDateTime slotEnd = slot.endTime().atZone(TIMEZONE);
            assertTrue(slotEnd.getHour() <= 12);
            if (slotEnd.getHour() == 12) {
                assertEquals(0, slotEnd.getMinute());
            }
        });
    }

    @Test
    void shouldFilterConflictingBusySlots() {
        // Given: Business hours Monday 9:00-17:00
        List<BusinessHours> businessHours = List.of(
            new BusinessHours(TENANT_ID, DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(17, 0))
        );

        // Busy slot: 10:00-11:00
        Instant busyStart = ZonedDateTime.of(
            LocalDate.of(2026, 2, 2),
            LocalTime.of(10, 0),
            TIMEZONE
        ).toInstant();
        Instant busyEnd = ZonedDateTime.of(
            LocalDate.of(2026, 2, 2),
            LocalTime.of(11, 0),
            TIMEZONE
        ).toInstant();
        TimeSlot busySlot = new TimeSlot(busyStart, busyEnd);

        AvailabilityResult availabilityResult = new AvailabilityResult(
            List.of(busySlot),
            List.of()
        );

        // Monday 2026-02-02
        Instant queryStart = ZonedDateTime.of(
            LocalDate.of(2026, 2, 2),
            LocalTime.of(0, 0),
            TIMEZONE
        ).toInstant();
        Instant queryEnd = ZonedDateTime.of(
            LocalDate.of(2026, 2, 2),
            LocalTime.of(23, 59),
            TIMEZONE
        ).toInstant();

        // When: Generate 60-minute slots every 30 minutes
        List<TimeSlot> slots = AvailabilityChecker.findAvailableSlots(
            availabilityResult,
            businessHours,
            60,
            30,
            queryStart,
            queryEnd,
            TIMEZONE
        );

        // Then: No slot should overlap with busy slot (10:00-11:00)
        slots.forEach(slot ->
            assertFalse(slot.overlaps(busySlot),
                "Slot " + slot + " should not overlap with busy slot " + busySlot)
        );
    }

    @Test
    void shouldSkipClosedDays() {
        // Given: Monday open 9:00-17:00, Tuesday closed
        List<BusinessHours> businessHours = List.of(
            new BusinessHours(TENANT_ID, DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(17, 0)),
            BusinessHours.closed(TENANT_ID, DayOfWeek.TUESDAY)
        );

        // Monday-Tuesday 2026-02-02 to 2026-02-03
        Instant queryStart = ZonedDateTime.of(
            LocalDate.of(2026, 2, 2),
            LocalTime.of(0, 0),
            TIMEZONE
        ).toInstant();
        Instant queryEnd = ZonedDateTime.of(
            LocalDate.of(2026, 2, 3),
            LocalTime.of(23, 59),
            TIMEZONE
        ).toInstant();

        AvailabilityResult availabilityResult = new AvailabilityResult(List.of(), List.of());

        // When
        List<TimeSlot> slots = AvailabilityChecker.findAvailableSlots(
            availabilityResult,
            businessHours,
            60,
            30,
            queryStart,
            queryEnd,
            TIMEZONE
        );

        // Then: All slots should be on Monday only
        slots.forEach(slot -> {
            LocalDate slotDate = slot.startTime().atZone(TIMEZONE).toLocalDate();
            assertEquals(LocalDate.of(2026, 2, 2), slotDate);
        });
    }

    @Test
    void shouldHandleSlotIntervalSmallerThanDuration() {
        // Given: Business hours Monday 9:00-12:00
        List<BusinessHours> businessHours = List.of(
            new BusinessHours(TENANT_ID, DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(12, 0))
        );

        Instant queryStart = ZonedDateTime.of(
            LocalDate.of(2026, 2, 2),
            LocalTime.of(0, 0),
            TIMEZONE
        ).toInstant();
        Instant queryEnd = ZonedDateTime.of(
            LocalDate.of(2026, 2, 2),
            LocalTime.of(23, 59),
            TIMEZONE
        ).toInstant();

        AvailabilityResult availabilityResult = new AvailabilityResult(List.of(), List.of());

        // When: 60-minute slots every 15 minutes
        List<TimeSlot> slots = AvailabilityChecker.findAvailableSlots(
            availabilityResult,
            businessHours,
            60,
            15,
            queryStart,
            queryEnd,
            TIMEZONE
        );

        // Then: Should have overlapping slots (9:00-10:00, 9:15-10:15, 9:30-10:30, etc.)
        assertTrue(slots.size() > 3);

        // Check slots start 15 minutes apart
        for (int i = 1; i < Math.min(slots.size(), 5); i++) {
            long minutesApart = Duration.between(
                slots.get(i - 1).startTime(),
                slots.get(i).startTime()
            ).toMinutes();
            assertEquals(15, minutesApart);
        }
    }

    @Test
    void shouldRespectQueryTimeRange() {
        // Given: Business hours Monday 9:00-17:00
        List<BusinessHours> businessHours = List.of(
            new BusinessHours(TENANT_ID, DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(17, 0))
        );

        // Query only from 10:00 to 14:00
        Instant queryStart = ZonedDateTime.of(
            LocalDate.of(2026, 2, 2),
            LocalTime.of(10, 0),
            TIMEZONE
        ).toInstant();
        Instant queryEnd = ZonedDateTime.of(
            LocalDate.of(2026, 2, 2),
            LocalTime.of(14, 0),
            TIMEZONE
        ).toInstant();

        AvailabilityResult availabilityResult = new AvailabilityResult(List.of(), List.of());

        // When
        List<TimeSlot> slots = AvailabilityChecker.findAvailableSlots(
            availabilityResult,
            businessHours,
            60,
            30,
            queryStart,
            queryEnd,
            TIMEZONE
        );

        // Then: All slots should be within 10:00-14:00
        slots.forEach(slot -> {
            ZonedDateTime slotStart = slot.startTime().atZone(TIMEZONE);
            ZonedDateTime slotEnd = slot.endTime().atZone(TIMEZONE);

            assertTrue(slotStart.getHour() >= 10, "Slot start should be >= 10:00");
            assertTrue(slotEnd.getHour() <= 14, "Slot end should be <= 14:00");
        });

        // First slot should start at 10:00
        assertEquals(10, slots.getFirst().startTime().atZone(TIMEZONE).getHour());
    }

    @Test
    void shouldHandleMultipleDays() {
        // Given: Monday-Friday 9:00-17:00
        List<BusinessHours> businessHours = List.of(
            new BusinessHours(TENANT_ID, DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(17, 0)),
            new BusinessHours(TENANT_ID, DayOfWeek.TUESDAY, LocalTime.of(9, 0), LocalTime.of(17, 0)),
            new BusinessHours(TENANT_ID, DayOfWeek.WEDNESDAY, LocalTime.of(9, 0), LocalTime.of(17, 0))
        );

        // Monday-Wednesday 2026-02-02 to 2026-02-04
        Instant queryStart = ZonedDateTime.of(
            LocalDate.of(2026, 2, 2),
            LocalTime.of(0, 0),
            TIMEZONE
        ).toInstant();
        Instant queryEnd = ZonedDateTime.of(
            LocalDate.of(2026, 2, 4),
            LocalTime.of(23, 59),
            TIMEZONE
        ).toInstant();

        AvailabilityResult availabilityResult = new AvailabilityResult(List.of(), List.of());

        // When
        List<TimeSlot> slots = AvailabilityChecker.findAvailableSlots(
            availabilityResult,
            businessHours,
            60,
            60,
            queryStart,
            queryEnd,
            TIMEZONE
        );

        // Then: Should have slots across 3 days
        // Each day has 8 hours (9:00-17:00), 60-minute slots every 60 minutes = 8 slots per day
        assertEquals(24, slots.size()); // 8 slots * 3 days

        // Verify slots are sorted chronologically
        for (int i = 1; i < slots.size(); i++) {
            assertTrue(slots.get(i).startTime().isAfter(slots.get(i - 1).startTime()));
        }
    }

    @Test
    void shouldThrowExceptionForInvalidParameters() {
        List<BusinessHours> businessHours = List.of(
            new BusinessHours(TENANT_ID, DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(17, 0))
        );

        Instant queryStart = Instant.now();
        Instant queryEnd = queryStart.plus(Duration.ofDays(1));
        AvailabilityResult availabilityResult = new AvailabilityResult(List.of(), List.of());

        // Null availability result
        assertThrows(IllegalArgumentException.class, () ->
            AvailabilityChecker.findAvailableSlots(
                null, businessHours, 60, 30, queryStart, queryEnd, TIMEZONE
            )
        );

        // Empty business hours
        assertThrows(IllegalArgumentException.class, () ->
            AvailabilityChecker.findAvailableSlots(
                availabilityResult, List.of(), 60, 30, queryStart, queryEnd, TIMEZONE
            )
        );

        // Invalid service duration
        assertThrows(IllegalArgumentException.class, () ->
            AvailabilityChecker.findAvailableSlots(
                availabilityResult, businessHours, 0, 30, queryStart, queryEnd, TIMEZONE
            )
        );

        // Invalid slot interval
        assertThrows(IllegalArgumentException.class, () ->
            AvailabilityChecker.findAvailableSlots(
                availabilityResult, businessHours, 60, 0, queryStart, queryEnd, TIMEZONE
            )
        );

        // Null timezone
        assertThrows(IllegalArgumentException.class, () ->
            AvailabilityChecker.findAvailableSlots(
                availabilityResult, businessHours, 60, 30, queryStart, queryEnd, null
            )
        );

        // Invalid time range (end before start)
        assertThrows(IllegalArgumentException.class, () ->
            AvailabilityChecker.findAvailableSlots(
                availabilityResult, businessHours, 60, 30, queryEnd, queryStart, TIMEZONE
            )
        );
    }

    @Test
    void shouldHandleDifferentTimezones() {
        // Given: Business hours in New York timezone
        ZoneId nyTimezone = ZoneId.of("America/New_York");
        List<BusinessHours> businessHours = List.of(
            new BusinessHours(TENANT_ID, DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(17, 0))
        );

        // Monday 2026-02-02 in New York
        Instant queryStart = ZonedDateTime.of(
            LocalDate.of(2026, 2, 2),
            LocalTime.of(0, 0),
            nyTimezone
        ).toInstant();
        Instant queryEnd = ZonedDateTime.of(
            LocalDate.of(2026, 2, 2),
            LocalTime.of(23, 59),
            nyTimezone
        ).toInstant();

        AvailabilityResult availabilityResult = new AvailabilityResult(List.of(), List.of());

        // When
        List<TimeSlot> slots = AvailabilityChecker.findAvailableSlots(
            availabilityResult,
            businessHours,
            60,
            60,
            queryStart,
            queryEnd,
            nyTimezone
        );

        // Then: Slots should respect NY timezone
        assertFalse(slots.isEmpty());

        // First slot should be at 9:00 AM NY time
        ZonedDateTime firstSlotNY = slots.getFirst().startTime().atZone(nyTimezone);
        assertEquals(9, firstSlotNY.getHour());
    }
}
