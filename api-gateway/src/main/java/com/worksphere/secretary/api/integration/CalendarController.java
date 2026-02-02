package com.worksphere.secretary.api.integration;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.integration.api.dto.*;
import com.worksphere.secretary.integration.api.mapper.CalendarDtoMapper;
import com.worksphere.secretary.integration.application.CalendarApplicationService;
import com.worksphere.secretary.integration.domain.CalendarProvider;
import com.worksphere.secretary.integration.domain.calendar.*;
import com.worksphere.secretary.tenant.application.TenantService;
import com.worksphere.secretary.tenant.domain.ServiceDefinition;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * REST controller for calendar operations.
 * Provides endpoints for managing calendar events and checking availability.
 */
@RestController
@RequestMapping("/api/integration/calendar")
public class CalendarController {

    private static final Logger logger = LoggerFactory.getLogger(CalendarController.class);

    private final CalendarApplicationService calendarService;
    private final CalendarDtoMapper mapper;
    private final TenantService tenantService;

    public CalendarController(
            CalendarApplicationService calendarService,
            CalendarDtoMapper mapper,
            TenantService tenantService
    ) {
        this.calendarService = calendarService;
        this.mapper = mapper;
        this.tenantService = tenantService;
    }

    /**
     * Check availability in the calendar for a given time range.
     * <p>
     * GET /api/v1/integration/calendar/availability?tenantId=xxx&provider=GOOGLE_CALENDAR&startTime=...&endTime=...
     */
    @GetMapping("/availability")
    public ResponseEntity<AvailabilityResponse> checkAvailability(
            @RequestParam String tenantId,
            @RequestParam CalendarProvider provider,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startTime,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endTime
    ) {
        logger.info("Checking availability for tenant={}, provider={}, startTime={}, endTime={}",
            tenantId, provider, startTime, endTime);

        Result<AvailabilityResult> result = calendarService.checkAvailability(
            TenantId.of(tenantId),
            provider,
            startTime,
            endTime
        );

        if (result.isFailure()) {
            logger.error("Failed to check availability: {}", result.getError().orElse("Unknown error"));
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }

        AvailabilityResult availabilityResult = result.getValue()
            .orElseThrow(() -> new IllegalStateException("Success result has no value"));
        AvailabilityResponse response = mapper.toAvailabilityResponse(availabilityResult);
        return ResponseEntity.ok(response);
    }

    /**
     * Get available booking slots for a service.
     * <p>
     * GET /api/v1/integration/calendar/availability/slots?tenantId=xxx&provider=GOOGLE_CALENDAR&startTime=...&endTime=...&serviceId=xxx
     * or
     * GET /api/v1/integration/calendar/availability/slots?tenantId=xxx&provider=GOOGLE_CALENDAR&startTime=...&endTime=...&durationMinutes=60&slotIntervalMinutes=30
     */
    @GetMapping("/availability/slots")
    public ResponseEntity<AvailabilityResponse> getAvailableSlots(
            @RequestParam String tenantId,
            @RequestParam CalendarProvider provider,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startTime,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endTime,
            @RequestParam(required = false) UUID serviceId,
            @RequestParam(required = false) Integer durationMinutes,
            @RequestParam(required = false) Integer slotIntervalMinutes
    ) {
        TenantId tid = TenantId.of(tenantId);

        logger.info("Getting available slots for tenant={}, provider={}, startTime={}, endTime={}, serviceId={}, durationMinutes={}, slotIntervalMinutes={}",
            tenantId, provider, startTime, endTime, serviceId, durationMinutes, slotIntervalMinutes);

        // Determine service duration
        int serviceDuration;
        // Default duration
        if (serviceId != null) {
            Optional<ServiceDefinition> serviceOpt = tenantService.findServiceById(tid, serviceId);
            if (serviceOpt.isEmpty()) {
                logger.error("Service not found: {}", serviceId);
                return ResponseEntity.badRequest().build();
            }
            serviceDuration = serviceOpt.get().getDurationMinutes();
        } else serviceDuration = Objects.requireNonNullElse(durationMinutes, 30);

        // Create availability query
        AvailabilityQuery query = slotIntervalMinutes != null
            ? AvailabilityQuery.withInterval(startTime, endTime, serviceDuration, slotIntervalMinutes)
            : AvailabilityQuery.of(startTime, endTime, serviceDuration);

        // Get available slots
        Result<List<TimeSlot>> slotsResult = calendarService.findAvailableSlots(tid, provider, query);

        if (slotsResult.isFailure()) {
            logger.error("Failed to get available slots: {}", slotsResult.getError().orElse("Unknown error"));
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }

        // Also get availability result for context (busy/free slots)
        Result<AvailabilityResult> availabilityResult = calendarService.checkAvailability(
            tid,
            provider,
            startTime,
            endTime
        );

        if (availabilityResult.isFailure()) {
            logger.error("Failed to check availability: {}", availabilityResult.getError().orElse("Unknown error"));
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }

        List<TimeSlot> availableSlots = slotsResult.getValue()
            .orElseThrow(() -> new IllegalStateException("Success result has no value"));
        AvailabilityResult availability = availabilityResult.getValue()
            .orElseThrow(() -> new IllegalStateException("Success result has no value"));

        AvailabilityResponse response = mapper.toAvailabilityResponseWithSlots(availability, availableSlots);
        return ResponseEntity.ok(response);
    }

    /**
     * Create a new calendar event.
     * <p>
     * POST /api/v1/integration/calendar/events?tenantId=xxx&provider=GOOGLE_CALENDAR
     */
    @PostMapping("/events")
    public ResponseEntity<CalendarEventResponse> createEvent(
            @RequestParam String tenantId,
            @RequestParam CalendarProvider provider,
            @Valid @RequestBody CreateEventDto dto
    ) {
        logger.info("Creating event for tenant={}, provider={}, summary={}",
            tenantId, provider, dto.summary());

        CreateEventRequest request = mapper.toCreateRequest(dto);

        Result<CalendarEvent> result = calendarService.createEvent(
            TenantId.of(tenantId),
            provider,
            request
        );

        if (result.isFailure()) {
            logger.error("Failed to create event: {}", result.getError().orElse("Unknown error"));
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }

        CalendarEvent event = result.getValue()
            .orElseThrow(() -> new IllegalStateException("Success result has no value"));
        CalendarEventResponse response = mapper.toEventResponse(event);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Update an existing calendar event.
     * <p>
     * PUT /api/v1/integration/calendar/events/{eventId}?tenantId=xxx&provider=GOOGLE_CALENDAR
     */
    @PutMapping("/events/{eventId}")
    public ResponseEntity<CalendarEventResponse> updateEvent(
            @PathVariable String eventId,
            @RequestParam String tenantId,
            @RequestParam CalendarProvider provider,
            @Valid @RequestBody UpdateEventDto dto
    ) {
        logger.info("Updating event ID={} for tenant={}, provider={}",
            eventId, tenantId, provider);

        UpdateEventRequest request = mapper.toUpdateRequest(dto);

        Result<CalendarEvent> result = calendarService.updateEvent(
            TenantId.of(tenantId),
            provider,
            eventId,
            request
        );

        if (result.isFailure()) {
            String errorMsg = result.getError().orElse("Unknown error");
            logger.error("Failed to update event ID={}: {}", eventId, errorMsg);

            if (errorMsg.contains("not found")) {
                return ResponseEntity.notFound().build();
            }

            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }

        CalendarEvent event = result.getValue()
            .orElseThrow(() -> new IllegalStateException("Success result has no value"));
        CalendarEventResponse response = mapper.toEventResponse(event);
        return ResponseEntity.ok(response);
    }

    /**
     * Delete a calendar event.
     * <p>
     * DELETE /api/v1/integration/calendar/events/{eventId}?tenantId=xxx&provider=GOOGLE_CALENDAR
     */
    @DeleteMapping("/events/{eventId}")
    public ResponseEntity<Void> deleteEvent(
            @PathVariable String eventId,
            @RequestParam String tenantId,
            @RequestParam CalendarProvider provider
    ) {
        logger.info("Deleting event ID={} for tenant={}, provider={}",
            eventId, tenantId, provider);

        Result<Void> result = calendarService.deleteEvent(
            TenantId.of(tenantId),
            provider,
            eventId
        );

        if (result.isFailure()) {
            String errorMsg = result.getError().orElse("Unknown error");
            logger.error("Failed to delete event ID={}: {}", eventId, errorMsg);

            if (errorMsg.contains("not found")) {
                return ResponseEntity.notFound().build();
            }

            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }

        return ResponseEntity.noContent().build();
    }

    /**
     * Get a single calendar event by ID.
     * <p>
     * GET /api/v1/integration/calendar/events/{eventId}?tenantId=xxx&provider=GOOGLE_CALENDAR
     */
    @GetMapping("/events/{eventId}")
    public ResponseEntity<CalendarEventResponse> getEvent(
            @PathVariable String eventId,
            @RequestParam String tenantId,
            @RequestParam CalendarProvider provider
    ) {
        logger.info("Getting event ID={} for tenant={}, provider={}",
            eventId, tenantId, provider);

        Result<CalendarEvent> result = calendarService.getEvent(
            TenantId.of(tenantId),
            provider,
            eventId
        );

        if (result.isFailure()) {
            String errorMsg = result.getError().orElse("Unknown error");
            logger.error("Failed to get event ID={}: {}", eventId, errorMsg);

            if (errorMsg.contains("not found")) {
                return ResponseEntity.notFound().build();
            }

            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }

        CalendarEvent event = result.getValue()
            .orElseThrow(() -> new IllegalStateException("Success result has no value"));
        CalendarEventResponse response = mapper.toEventResponse(event);
        return ResponseEntity.ok(response);
    }

    /**
     * List calendar events in a given time range.
     * <p>
     * GET /api/v1/integration/calendar/events?tenantId=xxx&provider=GOOGLE_CALENDAR&startTime=...&endTime=...
     */
    @GetMapping("/events")
    public ResponseEntity<List<CalendarEventResponse>> listEvents(
            @RequestParam String tenantId,
            @RequestParam CalendarProvider provider,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startTime,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endTime
    ) {
        logger.info("Listing events for tenant={}, provider={}, startTime={}, endTime={}",
            tenantId, provider, startTime, endTime);

        Result<List<CalendarEvent>> result = calendarService.listEvents(
            TenantId.of(tenantId),
            provider,
            startTime,
            endTime
        );

        if (result.isFailure()) {
            logger.error("Failed to list events: {}", result.getError().orElse("Unknown error"));
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }

        List<CalendarEvent> events = result.getValue()
            .orElseThrow(() -> new IllegalStateException("Success result has no value"));
        List<CalendarEventResponse> responses = mapper.toEventResponses(events);
        return ResponseEntity.ok(responses);
    }
}
