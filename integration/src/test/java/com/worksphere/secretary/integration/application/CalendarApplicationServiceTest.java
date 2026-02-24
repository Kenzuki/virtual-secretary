package com.worksphere.secretary.integration.application;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.integration.domain.CalendarProvider;
import com.worksphere.secretary.integration.domain.calendar.*;
import com.worksphere.secretary.tenant.application.TenantService;
import com.worksphere.secretary.tenant.domain.TenantConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CalendarApplicationServiceTest {

    /**
     * Named implementation whose class name contains "Google" so that
     * CalendarApplicationService.identifyProvider() maps it to GOOGLE_CALENDAR.
     */
    interface GoogleCalendarIntegration extends CalendarIntegration {}

    @Mock
    private GoogleCalendarIntegration googleIntegration;

    @Mock
    private OAuthTokenService tokenService;

    @Mock
    private TenantService tenantService;

    private CalendarApplicationService service;

    private TenantId tenantId;
    private CalendarProvider provider;

    @BeforeEach
    void setUp() {
        when(googleIntegration.providerType()).thenReturn(CalendarProvider.GOOGLE_CALENDAR);
        service = new CalendarApplicationService(List.of(googleIntegration), tokenService, tenantService);
        tenantId = TenantId.generate();
        provider = CalendarProvider.GOOGLE_CALENDAR;
    }

    @Test
    @DisplayName("checkAvailability should delegate to provider when connected")
    void checkAvailabilityShouldDelegateWhenConnected() {
        Instant start = Instant.now();
        Instant end = start.plusSeconds(3600);
        AvailabilityResult availability = new AvailabilityResult(List.of(), List.of());
        when(tokenService.hasActiveConnection(tenantId, provider)).thenReturn(true);
        when(googleIntegration.checkAvailability(tenantId, start, end))
                .thenReturn(Result.success(availability));

        Result<AvailabilityResult> result = service.checkAvailability(tenantId, provider, start, end);

        assertThat(result.isSuccess()).isTrue();
        verify(googleIntegration).checkAvailability(tenantId, start, end);
    }

    @Test
    @DisplayName("checkAvailability should return failure when not connected")
    void checkAvailabilityShouldReturnFailureWhenNotConnected() {
        when(tokenService.hasActiveConnection(tenantId, provider)).thenReturn(false);

        Result<AvailabilityResult> result = service.checkAvailability(
                tenantId, provider, Instant.now(), Instant.now().plusSeconds(3600)
        );

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent();
        verify(googleIntegration, never()).checkAvailability(any(), any(), any());
    }

    @Test
    @DisplayName("createEvent should delegate to provider when connected")
    void createEventShouldDelegateWhenConnected() {
        CreateEventRequest request = mock(CreateEventRequest.class);
        CalendarEvent event = mock(CalendarEvent.class);
        when(tokenService.hasActiveConnection(tenantId, provider)).thenReturn(true);
        when(googleIntegration.createEvent(tenantId, request)).thenReturn(Result.success(event));

        Result<CalendarEvent> result = service.createEvent(tenantId, provider, request);

        assertThat(result.isSuccess()).isTrue();
        verify(googleIntegration).createEvent(tenantId, request);
    }

    @Test
    @DisplayName("createEvent should return failure when provider not connected")
    void createEventShouldReturnFailureWhenNotConnected() {
        when(tokenService.hasActiveConnection(tenantId, provider)).thenReturn(false);

        Result<CalendarEvent> result = service.createEvent(tenantId, provider, mock(CreateEventRequest.class));

        assertThat(result.isFailure()).isTrue();
    }

    @Test
    @DisplayName("createEvent should return failure when provider not supported")
    void createEventShouldReturnFailureWhenProviderNotSupported() {
        Result<CalendarEvent> result = service.createEvent(
                tenantId, CalendarProvider.MICROSOFT_365, mock(CreateEventRequest.class)
        );

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent();
        assertThat(result.getError().get()).contains("not supported");
    }

    @Test
    @DisplayName("listEvents should delegate to provider when connected")
    void listEventsShouldDelegateWhenConnected() {
        Instant start = Instant.now();
        Instant end = start.plusSeconds(3600);
        when(tokenService.hasActiveConnection(tenantId, provider)).thenReturn(true);
        when(googleIntegration.listEvents(tenantId, start, end)).thenReturn(Result.success(List.of()));

        Result<List<CalendarEvent>> result = service.listEvents(tenantId, provider, start, end);

        assertThat(result.isSuccess()).isTrue();
    }

    @Test
    @DisplayName("findAvailableSlots should return failure when tenant not found")
    void findAvailableSlotsShouldReturnFailureWhenTenantNotFound() {
        when(tenantService.findById(tenantId)).thenReturn(Optional.empty());
        AvailabilityQuery query = mock(AvailabilityQuery.class);

        Result<List<TimeSlot>> result = service.findAvailableSlots(tenantId, provider, query);

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent();
        assertThat(result.getError().get()).contains("Tenant not found");
    }

    @Test
    @DisplayName("findAvailableSlots should return failure when calendar not available")
    void findAvailableSlotsShouldReturnFailureWhenCalendarNotAvailable() {
        TenantConfiguration tenant = mock(TenantConfiguration.class);
        when(tenantService.findById(tenantId)).thenReturn(Optional.of(tenant));
        when(tokenService.hasActiveConnection(tenantId, provider)).thenReturn(false);
        AvailabilityQuery query = mock(AvailabilityQuery.class);
        when(query.startTime()).thenReturn(Instant.now());
        when(query.endTime()).thenReturn(Instant.now().plusSeconds(3600));

        Result<List<TimeSlot>> result = service.findAvailableSlots(tenantId, provider, query);

        assertThat(result.isFailure()).isTrue();
    }
}
