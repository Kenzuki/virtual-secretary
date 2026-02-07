package com.worksphere.secretary.api.booking.dto;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Complete appointment data for API responses.
 */
public record AppointmentResponse(
        UUID id,
        UUID tenantId,
        UUID customerId,
        ServiceTypeDto serviceType,
        TimeSlotDto timeSlot,
        String status,
        String customerName,
        String customerPhone,
        String customerEmail,
        String notes,
        String cancellationReason,
        String sourceCallId,
        String calendarEventId,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
