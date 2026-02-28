package com.worksphere.secretary.api.booking;

import com.worksphere.secretary.api.booking.dto.AppointmentResponse;
import com.worksphere.secretary.api.booking.dto.PagedAppointmentResponse;
import com.worksphere.secretary.api.booking.mapper.AppointmentMapper;
import com.worksphere.secretary.booking.application.BookingApplicationService;
import com.worksphere.secretary.booking.domain.model.Appointment;
import com.worksphere.secretary.booking.domain.model.AppointmentStatus;
import com.worksphere.secretary.booking.domain.model.ServiceType;
import com.worksphere.secretary.booking.domain.model.TimeSlot;
import com.worksphere.secretary.infrastructure.security.ApiKeyPrincipal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AppointmentController.class)
@ActiveProfiles("test")
class AppointmentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BookingApplicationService bookingService;

    @MockitoBean
    private AppointmentMapper appointmentMapper;

    @MockitoBean
    private Authentication authentication;

    private final UUID tenantId = UUID.randomUUID();

    @Test
    void shouldRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/appointments"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser
    void shouldListAppointmentsPaginated() throws Exception {
        // Given
        ApiKeyPrincipal principal = new ApiKeyPrincipal("test-key", tenantId.toString(), "test-tenant");
        when(authentication.getPrincipal()).thenReturn(principal);

        Appointment appointment = createTestAppointment();
        Page<Appointment> page = new PageImpl<>(List.of(appointment), PageRequest.of(0, 20), 1);
        PagedAppointmentResponse response = mock(PagedAppointmentResponse.class);

        when(bookingService.findAppointmentsByTenant(eq(tenantId), any())).thenReturn(page);
        when(appointmentMapper.toPagedResponse(page)).thenReturn(response);

        // When/Then
        mockMvc.perform(get("/api/appointments")
                        .param("page", "0")
                        .param("size", "20")
                        .principal(authentication))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser
    void shouldListAppointmentsWithStatusFilter() throws Exception {
        // Given
        ApiKeyPrincipal principal = new ApiKeyPrincipal("test-key", tenantId.toString(), "test-tenant");
        when(authentication.getPrincipal()).thenReturn(principal);

        Page<Appointment> page = new PageImpl<>(List.of(), PageRequest.of(0, 20), 0);
        PagedAppointmentResponse response = mock(PagedAppointmentResponse.class);

        when(bookingService.findAppointmentsByTenantAndStatus(eq(tenantId), eq(AppointmentStatus.SCHEDULED), any()))
                .thenReturn(page);
        when(appointmentMapper.toPagedResponse(page)).thenReturn(response);

        // When/Then
        mockMvc.perform(get("/api/appointments")
                        .param("status", "SCHEDULED")
                        .principal(authentication))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser
    void shouldReturnBadRequestForInvalidStatus() throws Exception {
        // Given
        ApiKeyPrincipal principal = new ApiKeyPrincipal("test-key", tenantId.toString(), "test-tenant");
        when(authentication.getPrincipal()).thenReturn(principal);

        // When/Then
        mockMvc.perform(get("/api/appointments")
                        .param("status", "INVALID_STATUS")
                        .principal(authentication))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser
    void shouldGetSingleAppointment() throws Exception {
        // Given
        ApiKeyPrincipal principal = new ApiKeyPrincipal("test-key", tenantId.toString(), "test-tenant");
        when(authentication.getPrincipal()).thenReturn(principal);

        Appointment appointment = createTestAppointment();
        UUID appointmentId = appointment.getId();
        AppointmentResponse response = mock(AppointmentResponse.class);

        when(bookingService.findAppointmentById(tenantId, appointmentId)).thenReturn(Optional.of(appointment));
        when(appointmentMapper.toResponse(appointment)).thenReturn(response);

        // When/Then
        mockMvc.perform(get("/api/appointments/" + appointmentId)
                        .principal(authentication))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser
    void shouldReturnNotFoundForNonExistentAppointment() throws Exception {
        // Given
        ApiKeyPrincipal principal = new ApiKeyPrincipal("test-key", tenantId.toString(), "test-tenant");
        when(authentication.getPrincipal()).thenReturn(principal);

        UUID nonExistentId = UUID.randomUUID();
        when(bookingService.findAppointmentById(eq(tenantId), eq(nonExistentId))).thenReturn(Optional.empty());

        // When/Then
        mockMvc.perform(get("/api/appointments/" + nonExistentId)
                        .principal(authentication))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser
    void shouldReturnBadRequestForInvalidUUID() throws Exception {
        // Given
        ApiKeyPrincipal principal = new ApiKeyPrincipal("test-key", tenantId.toString(), "test-tenant");
        when(authentication.getPrincipal()).thenReturn(principal);

        // When/Then
        mockMvc.perform(get("/api/appointments/not-a-uuid")
                        .principal(authentication))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser
    void shouldGetStatistics() throws Exception {
        // Given
        ApiKeyPrincipal principal = new ApiKeyPrincipal("test-key", tenantId.toString(), "test-tenant");
        when(authentication.getPrincipal()).thenReturn(principal);

        when(bookingService.countAppointmentsByTenant(tenantId)).thenReturn(10L);
        when(bookingService.countAppointmentsByTenantAndStatus(tenantId, AppointmentStatus.SCHEDULED)).thenReturn(3L);
        when(bookingService.countAppointmentsByTenantAndStatus(tenantId, AppointmentStatus.CONFIRMED)).thenReturn(2L);
        when(bookingService.countAppointmentsByTenantAndStatus(tenantId, AppointmentStatus.RESCHEDULED)).thenReturn(1L);
        when(bookingService.countAppointmentsByTenantAndStatus(tenantId, AppointmentStatus.COMPLETED)).thenReturn(3L);
        when(bookingService.countAppointmentsByTenantAndStatus(tenantId, AppointmentStatus.CANCELLED)).thenReturn(1L);

        // When/Then
        mockMvc.perform(get("/api/appointments/statistics")
                        .principal(authentication))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser
    void shouldReturnUnauthorizedWhenNoTenantPrincipal() throws Exception {
        // Given - authentication without ApiKeyPrincipal
        when(authentication.getPrincipal()).thenReturn("anonymous");

        // When/Then
        mockMvc.perform(get("/api/appointments")
                        .principal(authentication))
                .andExpect(status().isUnauthorized());
    }

    private Appointment createTestAppointment() {
        return Appointment.create(
                tenantId,
                UUID.randomUUID(),
                ServiceType.of("Test Service", 60),
                TimeSlot.of(LocalDateTime.now().plusDays(1), 60),
                "Test Customer",
                "+48123456789",
                "phone-idx",
                "test@example.com",
                null
        );
    }
}
