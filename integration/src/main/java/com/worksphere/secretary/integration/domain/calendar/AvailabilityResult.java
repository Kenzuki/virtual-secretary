package com.worksphere.secretary.integration.domain.calendar;

import java.util.List;

public record AvailabilityResult(
        List<TimeSlot> busySlots,
        List<TimeSlot> freeSlots
) {
    public AvailabilityResult {
        if (busySlots == null) {
            busySlots = List.of();
        } else {
            busySlots = List.copyOf(busySlots);
        }
        if (freeSlots == null) {
            freeSlots = List.of();
        } else {
            freeSlots = List.copyOf(freeSlots);
        }
    }

    public boolean isAvailable(TimeSlot requestedSlot) {
        return busySlots.stream()
                .noneMatch(busy -> busy.overlaps(requestedSlot));
    }

    public boolean hasAnyAvailability() {
        return !freeSlots.isEmpty();
    }

    public boolean isCompletelyBusy() {
        return freeSlots.isEmpty() && !busySlots.isEmpty();
    }
}
