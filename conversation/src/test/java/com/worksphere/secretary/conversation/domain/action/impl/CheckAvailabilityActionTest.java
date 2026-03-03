package com.worksphere.secretary.conversation.domain.action.impl;

import com.worksphere.secretary.conversation.domain.action.ActionContext;
import com.worksphere.secretary.conversation.domain.action.ActionResult;
import com.worksphere.secretary.conversation.domain.model.*;
import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.integration.domain.calendar.AvailabilityResult;
import com.worksphere.secretary.integration.domain.calendar.CalendarIntegration;
import com.worksphere.secretary.integration.domain.calendar.TimeSlot;
import com.worksphere.secretary.tenant.application.TenantService;
import com.worksphere.secretary.tenant.domain.ServiceDefinition;
import com.worksphere.secretary.tenant.domain.TenantConfiguration;
import com.worksphere.secretary.tenant.infrastructure.persistence.ServiceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CheckAvailabilityActionTest {

    @Mock
    private CalendarIntegration calendarIntegration;

    @Mock
    private ServiceRepository serviceRepository;

    @Mock
    private TenantService tenantService;

    private CheckAvailabilityAction action;
    private TenantId tenantId;
    private Conversation conversation;

    @BeforeEach
    void setUp() {
        action = new CheckAvailabilityAction(calendarIntegration, serviceRepository, tenantService);
        tenantId = new TenantId(UUID.randomUUID());
        conversation = Conversation.start(tenantId.value(), CallerId.of("+1234567890"));

        TenantConfiguration mockTenant = mock(TenantConfiguration.class);
        lenient().when(mockTenant.getTimezone()).thenReturn(ZoneId.of("Europe/Warsaw"));
        lenient().when(tenantService.findById(tenantId)).thenReturn(Optional.of(mockTenant));
    }

    @Test
    void shouldHaveCorrectName() {
        // Then
        assertThat(action.getName()).isEqualTo("CHECK_AVAILABILITY");
    }

    @Test
    void shouldHaveDescription() {
        // When
        String description = action.getDescription();

        // Then
        assertThat(description).isNotBlank();
        assertThat(description).containsIgnoringCase("availability");
    }

    @Test
    void shouldCheckAvailabilitySuccessfullyWhenSlotIsAvailable() {
        // Given
        LocalDateTime requestedTime = LocalDateTime.now().plusDays(1).withHour(14).withMinute(0);
        ConversationSlot slots = ConversationSlot.of(Map.of(
            "datetime_iso", requestedTime.toString()
        ));
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.INFO_QUERY), slots);

        Instant startInstant = requestedTime.atZone(ZoneId.of("Europe/Warsaw")).toInstant();
        Instant endInstant = startInstant.plus(60, ChronoUnit.MINUTES);

        TimeSlot requestedSlot = new TimeSlot(startInstant, endInstant);
        AvailabilityResult availabilityResult = new AvailabilityResult(
            List.of(), // busySlots
            List.of(requestedSlot) // freeSlots
        );

        when(calendarIntegration.checkAvailability(eq(tenantId), any(Instant.class), any(Instant.class)))
            .thenReturn(Result.success(availabilityResult));

        // When
        ActionResult<AvailabilityResult> result = action.execute(context);

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getData()).isPresent();
        assertThat(result.getMetadata("isAvailable")).isEqualTo(true);
        assertThat(result.getMetadata("requestedTime")).isNotNull();
        assertThat(result.getMetadata("durationMinutes")).isEqualTo(60);
        verify(calendarIntegration).checkAvailability(eq(tenantId), any(Instant.class), any(Instant.class));
    }

    @Test
    void shouldCheckAvailabilitySuccessfullyWhenSlotIsNotAvailable() {
        // Given
        LocalDateTime requestedTime = LocalDateTime.now().plusDays(1).withHour(14).withMinute(0);
        ConversationSlot slots = ConversationSlot.of(Map.of(
            "datetime_iso", requestedTime.toString()
        ));
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.INFO_QUERY), slots);

        Instant startInstant = requestedTime.atZone(ZoneId.of("Europe/Warsaw")).toInstant();
        Instant endInstant = startInstant.plus(60, ChronoUnit.MINUTES);

        TimeSlot busySlot = new TimeSlot(startInstant, endInstant);
        AvailabilityResult availabilityResult = new AvailabilityResult(
            List.of(busySlot), // busySlots
            List.of() // freeSlots
        );

        when(calendarIntegration.checkAvailability(eq(tenantId), any(Instant.class), any(Instant.class)))
            .thenReturn(Result.success(availabilityResult));

        // When
        ActionResult<AvailabilityResult> result = action.execute(context);

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getData()).isPresent();
        assertThat(result.getMetadata("isAvailable")).isEqualTo(false);
        assertThat(result.getMetadata("reason")).isEqualTo("Time slot conflicts with existing appointments");
    }

    @Test
    void shouldUseServiceDurationWhenServiceTypeProvided() {
        // Given
        LocalDateTime requestedTime = LocalDateTime.now().plusDays(1).withHour(14).withMinute(0);
        ConversationSlot slots = ConversationSlot.of(Map.of(
            "datetime_iso", requestedTime.toString(),
            "service_type", "Haircut"
        ));
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.INFO_QUERY), slots);

        ServiceDefinition service = mock(ServiceDefinition.class);
        when(service.getName()).thenReturn("Haircut");
        when(service.getDurationMinutes()).thenReturn(30);
        when(serviceRepository.findByTenantIdAndName(tenantId.value(), "Haircut"))
            .thenReturn(Optional.of(service));

        Instant startInstant = requestedTime.atZone(ZoneId.of("Europe/Warsaw")).toInstant();
        Instant endInstant = startInstant.plus(30, ChronoUnit.MINUTES);

        TimeSlot requestedSlot = new TimeSlot(startInstant, endInstant);
        AvailabilityResult availabilityResult = new AvailabilityResult(
            List.of(), // busySlots
            List.of(requestedSlot) // freeSlots
        );

        when(calendarIntegration.checkAvailability(eq(tenantId), any(Instant.class), any(Instant.class)))
            .thenReturn(Result.success(availabilityResult));

        // When
        ActionResult<AvailabilityResult> result = action.execute(context);

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getMetadata("durationMinutes")).isEqualTo(30);
        verify(serviceRepository).findByTenantIdAndName(tenantId.value(), "Haircut");
    }

    @Test
    void shouldUseDefaultDurationWhenServiceNotFound() {
        // Given
        LocalDateTime requestedTime = LocalDateTime.now().plusDays(1).withHour(14).withMinute(0);
        ConversationSlot slots = ConversationSlot.of(Map.of(
            "datetime_iso", requestedTime.toString(),
            "service_type", "UnknownService"
        ));
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.INFO_QUERY), slots);

        when(serviceRepository.findByTenantIdAndName(tenantId.value(), "UnknownService"))
            .thenReturn(Optional.empty());

        Instant startInstant = requestedTime.atZone(ZoneId.of("Europe/Warsaw")).toInstant();
        Instant endInstant = startInstant.plus(60, ChronoUnit.MINUTES);

        TimeSlot requestedSlot = new TimeSlot(startInstant, endInstant);
        AvailabilityResult availabilityResult = new AvailabilityResult(
            List.of(), // busySlots
            List.of(requestedSlot) // freeSlots
        );

        when(calendarIntegration.checkAvailability(eq(tenantId), any(Instant.class), any(Instant.class)))
            .thenReturn(Result.success(availabilityResult));

        // When
        ActionResult<AvailabilityResult> result = action.execute(context);

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getMetadata("durationMinutes")).isEqualTo(60); // Default
        verify(serviceRepository).findByTenantIdAndName(tenantId.value(), "UnknownService");
    }

    @Test
    void shouldUseDefaultDurationWhenServiceTypeNotProvided() {
        // Given
        LocalDateTime requestedTime = LocalDateTime.now().plusDays(1).withHour(14).withMinute(0);
        ConversationSlot slots = ConversationSlot.of(Map.of(
            "datetime_iso", requestedTime.toString()
        ));
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.INFO_QUERY), slots);

        Instant startInstant = requestedTime.atZone(ZoneId.of("Europe/Warsaw")).toInstant();
        Instant endInstant = startInstant.plus(60, ChronoUnit.MINUTES);

        TimeSlot requestedSlot = new TimeSlot(startInstant, endInstant);
        AvailabilityResult availabilityResult = new AvailabilityResult(
            List.of(), // busySlots
            List.of(requestedSlot) // freeSlots
        );

        when(calendarIntegration.checkAvailability(eq(tenantId), any(Instant.class), any(Instant.class)))
            .thenReturn(Result.success(availabilityResult));

        // When
        ActionResult<AvailabilityResult> result = action.execute(context);

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getMetadata("durationMinutes")).isEqualTo(60); // Default
        verifyNoInteractions(serviceRepository);
    }

    @Test
    void shouldFailWhenDateTimeNotProvided() {
        // Given
        ConversationSlot slots = ConversationSlot.empty();
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.INFO_QUERY), slots);

        // When
        ActionResult<AvailabilityResult> result = action.execute(context);

        // Then
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorMessage().orElse("")).contains("date and time");
        verifyNoInteractions(calendarIntegration);
    }

    @Test
    void shouldFailWhenCalendarIntegrationFails() {
        // Given
        LocalDateTime requestedTime = LocalDateTime.now().plusDays(1).withHour(14).withMinute(0);
        ConversationSlot slots = ConversationSlot.of(Map.of(
            "datetime_iso", requestedTime.toString()
        ));
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.INFO_QUERY), slots);

        when(calendarIntegration.checkAvailability(eq(tenantId), any(Instant.class), any(Instant.class)))
            .thenReturn(Result.failure("Calendar service unavailable"));

        // When
        ActionResult<AvailabilityResult> result = action.execute(context);

        // Then
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorMessage().orElse("")).contains("trouble checking the calendar");
        verify(calendarIntegration).checkAvailability(eq(tenantId), any(Instant.class), any(Instant.class));
    }

    @Test
    void shouldIncludeMetadataInSuccessResult() {
        // Given
        LocalDateTime requestedTime = LocalDateTime.now().plusDays(1).withHour(14).withMinute(0);
        ConversationSlot slots = ConversationSlot.of(Map.of(
            "datetime_iso", requestedTime.toString()
        ));
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.INFO_QUERY), slots);

        Instant startInstant = requestedTime.atZone(ZoneId.of("Europe/Warsaw")).toInstant();
        Instant endInstant = startInstant.plus(60, ChronoUnit.MINUTES);

        TimeSlot freeSlot = new TimeSlot(startInstant, endInstant);
        TimeSlot busySlot = new TimeSlot(
            startInstant.plus(2, ChronoUnit.HOURS),
            startInstant.plus(3, ChronoUnit.HOURS)
        );
        AvailabilityResult availabilityResult = new AvailabilityResult(
            List.of(busySlot), // busySlots
            List.of(freeSlot) // freeSlots
        );

        when(calendarIntegration.checkAvailability(eq(tenantId), any(Instant.class), any(Instant.class)))
            .thenReturn(Result.success(availabilityResult));

        // When
        ActionResult<AvailabilityResult> result = action.execute(context);

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.hasMetadata("requestedTime")).isTrue();
        assertThat(result.hasMetadata("durationMinutes")).isTrue();
        assertThat(result.hasMetadata("isAvailable")).isTrue();
        assertThat(result.hasMetadata("busySlotsCount")).isTrue();
        assertThat(result.hasMetadata("freeSlotsCount")).isTrue();
        assertThat(result.getMetadata("busySlotsCount")).isEqualTo(1);
        assertThat(result.getMetadata("freeSlotsCount")).isEqualTo(1);
    }

    @Test
    void canExecute_shouldReturnTrueWhenDateTimePresent() {
        // Given
        LocalDateTime requestedTime = LocalDateTime.now().plusDays(1).withHour(14).withMinute(0);
        ConversationSlot slots = ConversationSlot.of(Map.of(
            "datetime_iso", requestedTime.toString()
        ));
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.INFO_QUERY), slots);

        // When & Then
        assertThat(action.canExecute(context)).isTrue();
    }

    @Test
    void canExecute_shouldReturnFalseWhenDateTimeNotPresent() {
        // Given
        ConversationSlot slots = ConversationSlot.empty();
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.INFO_QUERY), slots);

        // When & Then
        assertThat(action.canExecute(context)).isFalse();
    }

    @Test
    void shouldHandleExceptionGracefully() {
        // Given
        LocalDateTime requestedTime = LocalDateTime.now().plusDays(1).withHour(14).withMinute(0);
        ConversationSlot slots = ConversationSlot.of(Map.of(
            "datetime_iso", requestedTime.toString()
        ));
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.INFO_QUERY), slots);

        when(calendarIntegration.checkAvailability(eq(tenantId), any(Instant.class), any(Instant.class)))
            .thenThrow(new RuntimeException("Unexpected error"));

        // When
        ActionResult<AvailabilityResult> result = action.execute(context);

        // Then
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorMessage().orElse("")).contains("couldn't check availability");
    }
}
