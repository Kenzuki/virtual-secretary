package com.worksphere.secretary.booking.application;

import com.worksphere.secretary.booking.domain.model.Appointment;
import com.worksphere.secretary.booking.domain.model.ServiceType;
import com.worksphere.secretary.booking.domain.model.TimeSlot;
import com.worksphere.secretary.booking.infrastructure.eventstore.DomainEventStore;
import com.worksphere.secretary.booking.infrastructure.outbox.OutboxPublisher;
import com.worksphere.secretary.booking.repository.AppointmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AppointmentApplicationServiceTest {

    @Mock
    private AppointmentRepository appointmentRepository;

    @Mock
    private DomainEventStore eventStore;

    @Mock
    private OutboxPublisher outboxPublisher;

    private AppointmentApplicationService service;

    private UUID tenantId;
    private Appointment appointment;

    @BeforeEach
    void setUp() {
        service = new AppointmentApplicationService(appointmentRepository, eventStore, outboxPublisher);
        tenantId = UUID.randomUUID();
        appointment = Appointment.create(
                tenantId,
                UUID.randomUUID(),
                ServiceType.of("Haircut", 30),
                TimeSlot.of(LocalDateTime.now().plusDays(1), 30),
                "John Doe",
                "+48123456789",
                "phone-idx",
                "john@example.com",
                "call-123"
        );
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    @DisplayName("should save appointment and store domain events")
    void shouldSaveAppointmentAndStoreDomainEvents() {
        Appointment saved = service.save(appointment);

        assertThat(saved).isNotNull();
        verify(appointmentRepository).save(appointment);
        verify(eventStore).storeAll(
                any(),
                eq("Appointment"),
                eq(appointment.getId().toString()),
                eq(tenantId.toString())
        );
    }

    @Test
    @DisplayName("should publish events to outbox on save")
    void shouldPublishEventsToOutboxOnSave() {
        service.save(appointment);

        verify(outboxPublisher).publishAll(
                any(),
                eq("Appointment"),
                eq(appointment.getId().toString()),
                eq(tenantId.toString())
        );
    }

    @Test
    @DisplayName("should clear domain events after save")
    void shouldClearDomainEventsAfterSave() {
        assertThat(appointment.getDomainEvents()).isNotEmpty();

        service.save(appointment);

        assertThat(appointment.getDomainEvents()).isEmpty();
    }

    @Test
    @DisplayName("should not store events when appointment has no domain events")
    void shouldNotStoreEventsWhenNoEvents() {
        appointment.clearDomainEvents();

        service.save(appointment);

        verify(eventStore, never()).storeAll(any(), any(), any(), any());
        verify(outboxPublisher, never()).publishAll(any(), any(), any(), any());
    }

    @Test
    @DisplayName("should save all appointments in batch")
    void shouldSaveAllAppointments() {
        Appointment second = Appointment.create(
                tenantId,
                UUID.randomUUID(),
                ServiceType.of("Consultation", 60),
                TimeSlot.of(LocalDateTime.now().plusDays(2), 60),
                "Jane Doe",
                "+48987654321",
                "phone-idx-2",
                "jane@example.com",
                null
        );

        List<Appointment> result = service.saveAll(List.of(appointment, second));

        assertThat(result).hasSize(2);
        verify(appointmentRepository, times(2)).save(any(Appointment.class));
    }
}
