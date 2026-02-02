package com.worksphere.secretary.integration.api.mapper;

import com.worksphere.secretary.integration.api.dto.*;
import com.worksphere.secretary.integration.domain.calendar.*;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * MapStruct mapper for converting between DTOs and domain models.
 */
@Mapper(componentModel = "spring")
public interface CalendarDtoMapper {

    // DTO → Domain
    @Mapping(target = "attendees", source = "attendees")
    CreateEventRequest toCreateRequest(CreateEventDto dto);

    default UpdateEventRequest toUpdateRequest(UpdateEventDto dto) {
        return new UpdateEventRequest(
            Optional.ofNullable(dto.summary()),
            Optional.ofNullable(dto.description()),
            Optional.ofNullable(dto.startTime()),
            Optional.ofNullable(dto.endTime()),
            Optional.ofNullable(dto.location()),
            Optional.ofNullable(dto.attendees()).map(this::toDomainAttendees)
        );
    }

    Attendee toDomainAttendee(AttendeeDto dto);

    default List<Attendee> toDomainAttendees(List<AttendeeDto> dtos) {
        if (dtos == null) {
            return List.of();
        }
        return dtos.stream()
            .map(this::toDomainAttendee)
            .collect(Collectors.toList());
    }

    // Domain → DTO
    CalendarEventResponse toEventResponse(CalendarEvent event);

    @Mapping(target = "startTime", source = "startTime")
    @Mapping(target = "endTime", source = "endTime")
    TimeSlotDto toTimeSlotDto(TimeSlot timeSlot);

    @Mapping(target = "responseStatus", source = "responseStatus")
    AttendeeDto toAttendeeDto(Attendee attendee);

    default AvailabilityResponse toAvailabilityResponse(AvailabilityResult result) {
        List<TimeSlotDto> busySlots = result.busySlots().stream()
            .map(this::toTimeSlotDto)
            .collect(Collectors.toList());
        List<TimeSlotDto> freeSlots = result.freeSlots().stream()
            .map(this::toTimeSlotDto)
            .collect(Collectors.toList());

        return new AvailabilityResponse(busySlots, freeSlots, null);
    }

    default AvailabilityResponse toAvailabilityResponseWithSlots(
        AvailabilityResult result,
        List<TimeSlot> availableSlots
    ) {
        List<TimeSlotDto> busySlots = result.busySlots().stream()
            .map(this::toTimeSlotDto)
            .collect(Collectors.toList());
        List<TimeSlotDto> freeSlots = result.freeSlots().stream()
            .map(this::toTimeSlotDto)
            .collect(Collectors.toList());
        List<TimeSlotDto> availableSlotDtos = availableSlots.stream()
            .map(this::toTimeSlotDto)
            .collect(Collectors.toList());

        return new AvailabilityResponse(busySlots, freeSlots, availableSlotDtos);
    }

    List<CalendarEventResponse> toEventResponses(List<CalendarEvent> events);

    // Enum mappings
    default String mapEventStatus(EventStatus status) {
        return status != null ? status.name() : null;
    }

    default String mapAttendeeStatus(AttendeeStatus status) {
        return status != null ? status.name() : null;
    }

    default AttendeeStatus mapAttendeeStatus(String status) {
        if (status == null) {
            return AttendeeStatus.NEEDS_ACTION;
        }
        try {
            return AttendeeStatus.valueOf(status.toUpperCase());
        } catch (IllegalArgumentException e) {
            return AttendeeStatus.NEEDS_ACTION;
        }
    }
}
