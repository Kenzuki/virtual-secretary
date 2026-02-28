package com.worksphere.secretary.booking.application.query;

import com.worksphere.secretary.booking.domain.model.Appointment;
import com.worksphere.secretary.booking.domain.model.AppointmentStatus;
import com.worksphere.secretary.booking.domain.model.ServiceType;
import com.worksphere.secretary.booking.domain.model.TimeSlot;
import com.worksphere.secretary.booking.repository.AppointmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AppointmentQueryServiceTest {

    @Mock
    private AppointmentRepository appointmentRepository;

    private AppointmentQueryService service;

    private UUID tenantId;
    private UUID appointmentId;
    private Appointment appointment;

    @BeforeEach
    void setUp() {
        service = new AppointmentQueryService(appointmentRepository);
        tenantId = UUID.randomUUID();
        appointmentId = UUID.randomUUID();
        appointment = Appointment.create(
                tenantId,
                UUID.randomUUID(),
                ServiceType.of("Haircut", 30),
                TimeSlot.of(LocalDateTime.now().plusDays(1), 30),
                "John Doe",
                "+48123456789",
                "phone-idx",
                "john@example.com",
                null
        );
    }

    @Test
    @DisplayName("findById should return appointment when found")
    void findByIdShouldReturnAppointmentWhenFound() {
        when(appointmentRepository.findByIdAndTenantId(appointmentId, tenantId)).thenReturn(Optional.of(appointment));

        Optional<Appointment> result = service.findById(tenantId, appointmentId);

        assertThat(result).isPresent();
        assertThat(result.get()).isEqualTo(appointment);
    }

    @Test
    @DisplayName("findById should return empty when not found")
    void findByIdShouldReturnEmptyWhenNotFound() {
        when(appointmentRepository.findByIdAndTenantId(appointmentId, tenantId)).thenReturn(Optional.empty());

        Optional<Appointment> result = service.findById(tenantId, appointmentId);

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("findByTenantId should return page of appointments")
    void findByTenantIdShouldReturnPage() {
        Pageable pageable = Pageable.ofSize(10);
        Page<Appointment> page = new PageImpl<>(List.of(appointment));
        when(appointmentRepository.findByTenantId(tenantId, pageable)).thenReturn(page);

        Page<Appointment> result = service.findByTenantId(tenantId, pageable);

        assertThat(result.getContent()).hasSize(1);
        verify(appointmentRepository).findByTenantId(tenantId, pageable);
    }

    @Test
    @DisplayName("findByTenantIdAndStatus should filter by status")
    void findByTenantIdAndStatusShouldFilterByStatus() {
        Pageable pageable = Pageable.ofSize(10);
        Page<Appointment> page = new PageImpl<>(List.of(appointment));
        when(appointmentRepository.findByTenantIdAndStatus(tenantId, AppointmentStatus.SCHEDULED, pageable))
                .thenReturn(page);

        Page<Appointment> result = service.findByTenantIdAndStatus(tenantId, AppointmentStatus.SCHEDULED, pageable);

        assertThat(result.getContent()).hasSize(1);
        verify(appointmentRepository).findByTenantIdAndStatus(tenantId, AppointmentStatus.SCHEDULED, pageable);
    }

    @Test
    @DisplayName("findByCustomerId should scope results by tenantId")
    void findByCustomerIdShouldRequireTenantId() {
        UUID customerId = UUID.randomUUID();
        Pageable pageable = Pageable.ofSize(10);
        Page<Appointment> page = new PageImpl<>(List.of(appointment));
        when(appointmentRepository.findByTenantIdAndCustomerId(tenantId, customerId, pageable))
                .thenReturn(page);

        Page<Appointment> result = service.findByCustomerId(tenantId, customerId, pageable);

        assertThat(result.getContent()).hasSize(1);
        verify(appointmentRepository).findByTenantIdAndCustomerId(tenantId, customerId, pageable);
    }

    @Test
    @DisplayName("findUpcomingAppointments should delegate with correct parameters")
    void findUpcomingAppointmentsShouldDelegateWithCorrectParameters() {
        Pageable pageable = Pageable.ofSize(10);
        LocalDateTime from = LocalDateTime.now();
        Page<Appointment> page = new PageImpl<>(List.of(appointment));
        when(appointmentRepository.findByTenantIdAndTimeSlotStartAfter(tenantId, from, pageable)).thenReturn(page);

        Page<Appointment> result = service.findUpcomingAppointments(tenantId, from, pageable);

        assertThat(result.getContent()).hasSize(1);
        verify(appointmentRepository).findByTenantIdAndTimeSlotStartAfter(tenantId, from, pageable);
    }

    @Test
    @DisplayName("findByDateRange should delegate date range to repository")
    void findByDateRangeShouldDelegateDateRange() {
        Pageable pageable = Pageable.ofSize(10);
        LocalDateTime from = LocalDateTime.now();
        LocalDateTime to = from.plusDays(7);
        Page<Appointment> page = new PageImpl<>(List.of(appointment));
        when(appointmentRepository.findByTenantIdAndTimeSlotStartBetween(tenantId, from, to, pageable))
                .thenReturn(page);

        Page<Appointment> result = service.findByDateRange(tenantId, from, to, pageable);

        assertThat(result.getContent()).hasSize(1);
        verify(appointmentRepository).findByTenantIdAndTimeSlotStartBetween(tenantId, from, to, pageable);
    }

    @Test
    @DisplayName("countByTenantId should return count from repository")
    void countByTenantIdShouldReturnCount() {
        when(appointmentRepository.countByTenantId(tenantId)).thenReturn(7L);

        long count = service.countByTenantId(tenantId);

        assertThat(count).isEqualTo(7L);
    }

    @Test
    @DisplayName("countByTenantIdAndStatus should return filtered count")
    void countByTenantIdAndStatusShouldReturnFilteredCount() {
        when(appointmentRepository.countByTenantIdAndStatus(tenantId, AppointmentStatus.CONFIRMED))
                .thenReturn(3L);

        long count = service.countByTenantIdAndStatus(tenantId, AppointmentStatus.CONFIRMED);

        assertThat(count).isEqualTo(3L);
    }

    @Test
    @DisplayName("findBySourceCallId should return matching appointments")
    void findBySourceCallIdShouldReturnMatchingAppointments() {
        String callId = "call-123";
        when(appointmentRepository.findByTenantIdAndSourceCallId(tenantId, callId)).thenReturn(List.of(appointment));

        List<Appointment> result = service.findBySourceCallId(tenantId, callId);

        assertThat(result).hasSize(1);
        verify(appointmentRepository).findByTenantIdAndSourceCallId(tenantId, callId);
    }

    @Test
    @DisplayName("findByCalendarEventId should return appointment when found")
    void findByCalendarEventIdShouldReturnAppointment() {
        String eventId = "google-event-123";
        when(appointmentRepository.findByTenantIdAndCalendarEventId(tenantId, eventId)).thenReturn(Optional.of(appointment));

        Optional<Appointment> result = service.findByCalendarEventId(tenantId, eventId);

        assertThat(result).isPresent();
    }
}
