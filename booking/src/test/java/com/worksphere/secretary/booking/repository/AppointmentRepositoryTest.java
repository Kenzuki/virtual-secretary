package com.worksphere.secretary.booking.repository;

import com.worksphere.secretary.booking.domain.model.Appointment;
import com.worksphere.secretary.booking.domain.model.AppointmentStatus;
import com.worksphere.secretary.booking.domain.model.ServiceType;
import com.worksphere.secretary.booking.domain.model.TimeSlot;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

@DataJpaTest
@ActiveProfiles("test")
class AppointmentRepositoryTest {

    @Autowired
    private AppointmentRepository repository;

    private static final LocalDateTime BASE_TIME = LocalDateTime.of(2026, 3, 1, 10, 0);

    @Test
    void shouldSaveAndFindById() {
        // Given
        UUID tenantId = UUID.randomUUID();
        Appointment appointment = createAppointment(tenantId, BASE_TIME);

        // When
        Appointment saved = repository.save(appointment);

        // Then
        assertThat(saved.getId()).isNotNull();
        assertThat(repository.findById(saved.getId())).isPresent();
    }

    @Test
    void shouldFindByIdAndTenantId() {
        // Given
        UUID tenantId = UUID.randomUUID();
        Appointment appointment = createAppointment(tenantId, BASE_TIME);
        Appointment saved = repository.save(appointment);

        // When
        Optional<Appointment> found = repository.findByIdAndTenantId(saved.getId(), tenantId);

        // Then
        assertThat(found).isPresent();
        assertThat(found.get().getId()).isEqualTo(saved.getId());
    }

    @Test
    void shouldEnforceTenantIsolation() {
        // Given
        UUID tenantId1 = UUID.randomUUID();
        UUID tenantId2 = UUID.randomUUID();
        Appointment appointment = createAppointment(tenantId1, BASE_TIME);
        Appointment saved = repository.save(appointment);

        // When
        Optional<Appointment> found = repository.findByIdAndTenantId(saved.getId(), tenantId2);

        // Then
        assertThat(found).isEmpty();
    }

    @Test
    void shouldFindByTenantIdWithPagination() {
        // Given
        UUID tenantId = UUID.randomUUID();
        for (int i = 0; i < 15; i++) {
            repository.save(createAppointment(tenantId, BASE_TIME.plusHours(i)));
        }

        // When
        Page<Appointment> page = repository.findByTenantId(tenantId, PageRequest.of(0, 10));

        // Then
        assertThat(page.getTotalElements()).isEqualTo(15);
        assertThat(page.getTotalPages()).isEqualTo(2);
        assertThat(page.getContent()).hasSize(10);
    }

    @Test
    void shouldFindByTenantIdAndStatus() {
        // Given
        UUID tenantId = UUID.randomUUID();
        Appointment scheduled = createAppointment(tenantId, BASE_TIME);
        Appointment confirmed = createAppointment(tenantId, BASE_TIME.plusHours(1));
        confirmed.confirm();

        repository.saveAll(List.of(scheduled, confirmed));

        // When
        List<Appointment> scheduledList = repository.findByTenantIdAndStatus(tenantId, AppointmentStatus.SCHEDULED);
        List<Appointment> confirmedList = repository.findByTenantIdAndStatus(tenantId, AppointmentStatus.CONFIRMED);

        // Then
        assertThat(scheduledList).hasSize(1);
        assertThat(confirmedList).hasSize(1);
    }

    @Test
    void shouldFindByTenantIdAndStatusWithPagination() {
        // Given
        UUID tenantId = UUID.randomUUID();
        for (int i = 0; i < 12; i++) {
            repository.save(createAppointment(tenantId, BASE_TIME.plusHours(i)));
        }

        // When
        Page<Appointment> page = repository.findByTenantIdAndStatus(
                tenantId, AppointmentStatus.SCHEDULED, PageRequest.of(0, 10));

        // Then
        assertThat(page.getTotalElements()).isEqualTo(12);
        assertThat(page.getContent()).hasSize(10);
        assertThat(page.getContent()).allMatch(a -> a.getStatus() == AppointmentStatus.SCHEDULED);
    }

    @Test
    void shouldFindByTenantIdAndTimeSlotStartBetween() {
        // Given
        UUID tenantId = UUID.randomUUID();
        LocalDateTime from = BASE_TIME;
        LocalDateTime to = BASE_TIME.plusDays(1);

        repository.save(createAppointment(tenantId, BASE_TIME.plusHours(2)));
        repository.save(createAppointment(tenantId, BASE_TIME.plusHours(4)));
        repository.save(createAppointment(tenantId, BASE_TIME.plusDays(2))); // outside range

        // When
        Page<Appointment> page = repository.findByTenantIdAndTimeSlotStartBetween(
                tenantId, from, to, PageRequest.of(0, 10));

        // Then
        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getContent()).allMatch(a -> !a.getTimeSlot().start().isBefore(from) && a.getTimeSlot().start().isBefore(to));
    }

    @Test
    void shouldFindUpcomingAppointments() {
        // Given
        UUID tenantId = UUID.randomUUID();
        LocalDateTime futureTime = LocalDateTime.now().plusDays(1);

        Appointment scheduled = createAppointment(tenantId, futureTime);
        Appointment confirmed = createAppointment(tenantId, futureTime.plusHours(1));
        confirmed.confirm();
        Appointment cancelled = createAppointment(tenantId, futureTime.plusHours(2));
        cancelled.cancel("Test cancellation");

        repository.saveAll(List.of(scheduled, confirmed, cancelled));

        // When
        List<Appointment> upcoming = repository.findUpcomingAppointments(
                tenantId,
                LocalDateTime.now(),
                LocalDateTime.now().plusDays(7)
        );

        // Then
        assertThat(upcoming).hasSize(2);
        assertThat(upcoming).allMatch(Appointment::isActive);
    }

    @Test
    void shouldFindActiveAppointmentsByTenantId() {
        // Given
        UUID tenantId = UUID.randomUUID();
        LocalDateTime futureTime = LocalDateTime.now().plusDays(1);

        repository.save(createAppointment(tenantId, futureTime));
        repository.save(createAppointment(tenantId, futureTime.plusHours(1)));
        Appointment cancelled = createAppointment(tenantId, futureTime.plusHours(2));
        cancelled.cancel("reason");
        repository.save(cancelled);

        // When
        List<Appointment> active = repository.findActiveAppointmentsByTenantId(tenantId);

        // Then
        assertThat(active).hasSize(2);
        assertThat(active).allMatch(Appointment::isActive);
    }

    @Test
    void shouldFindByTenantIdAndCustomerPhone() {
        // Given
        UUID tenantId = UUID.randomUUID();
        String phone = "+48123456789";

        String phoneIndex = "phone-idx-test";
        Appointment appointment = Appointment.create(
                tenantId, UUID.randomUUID(),
                ServiceType.of("Haircut", 30),
                TimeSlot.of(BASE_TIME, 30),
                "Jan Kowalski", phone, phoneIndex, "jan@test.com", null
        );
        repository.save(appointment);

        // When
        List<Appointment> found = repository.findByTenantIdAndCustomerPhoneIndex(tenantId, phoneIndex);

        // Then
        assertThat(found).hasSize(1);
        assertThat(found.getFirst().getCustomerPhone()).isEqualTo(phone);
    }

    @Test
    void shouldCountByTenantId() {
        // Given
        UUID tenantId = UUID.randomUUID();
        for (int i = 0; i < 7; i++) {
            repository.save(createAppointment(tenantId, BASE_TIME.plusHours(i)));
        }

        // When
        long count = repository.countByTenantId(tenantId);

        // Then
        assertThat(count).isEqualTo(7);
    }

    @Test
    void shouldCountByTenantIdAndStatus() {
        // Given
        UUID tenantId = UUID.randomUUID();
        for (int i = 0; i < 5; i++) {
            repository.save(createAppointment(tenantId, BASE_TIME.plusHours(i)));
        }
        for (int i = 5; i < 8; i++) {
            Appointment a = createAppointment(tenantId, BASE_TIME.plusHours(i));
            a.confirm();
            repository.save(a);
        }

        // When
        long scheduledCount = repository.countByTenantIdAndStatus(tenantId, AppointmentStatus.SCHEDULED);
        long confirmedCount = repository.countByTenantIdAndStatus(tenantId, AppointmentStatus.CONFIRMED);

        // Then
        assertThat(scheduledCount).isEqualTo(5);
        assertThat(confirmedCount).isEqualTo(3);
    }

    @Test
    void shouldFindPotentialNoShows() {
        // Given
        UUID tenantId = UUID.randomUUID();
        LocalDateTime pastTime = LocalDateTime.now().minusDays(1);
        LocalDateTime futureTime = LocalDateTime.now().plusDays(1);

        Appointment pastScheduled = createAppointment(tenantId, pastTime);
        Appointment futureScheduled = createAppointment(tenantId, futureTime);
        Appointment pastCancelled = createAppointment(tenantId, pastTime.minusHours(2));
        pastCancelled.cancel("cancelled");

        repository.saveAll(List.of(pastScheduled, futureScheduled, pastCancelled));

        // When
        List<Appointment> noShows = repository.findPotentialNoShows(tenantId, LocalDateTime.now());

        // Then
        assertThat(noShows).hasSize(1);
        assertThat(noShows.getFirst().getTimeSlot().start()).isBefore(LocalDateTime.now());
    }

    @Test
    void shouldFindByTenantIdAndCustomerId() {
        // Given
        UUID tenantId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        Appointment appointment = Appointment.create(
                tenantId, customerId,
                ServiceType.of("Haircut", 30),
                TimeSlot.of(BASE_TIME, 30),
                "Test Customer", "+48000000000", "phone-idx", "test@example.com", null
        );
        repository.save(appointment);

        // When
        Page<Appointment> result = repository.findByTenantIdAndCustomerId(tenantId, customerId, PageRequest.of(0, 10));

        // Then
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().getFirst().getTenantId()).isEqualTo(tenantId);
    }

    @Test
    void shouldNotReturnAppointmentsForOtherTenantByCustomerId() {
        // Given
        UUID tenantA = UUID.randomUUID();
        UUID tenantB = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        Appointment appointment = Appointment.create(
                tenantA, customerId,
                ServiceType.of("Haircut", 30),
                TimeSlot.of(BASE_TIME, 30),
                "Test Customer", "+48000000000", "phone-idx", "test@example.com", null
        );
        repository.save(appointment);

        // When
        Page<Appointment> result = repository.findByTenantIdAndCustomerId(tenantB, customerId, PageRequest.of(0, 10));

        // Then
        assertThat(result.getTotalElements()).isZero();
    }

    @Test
    void shouldIsolateTenantData() {
        // Given
        UUID tenantA = UUID.randomUUID();
        UUID tenantB = UUID.randomUUID();

        repository.save(createAppointment(tenantA, BASE_TIME));
        repository.save(createAppointment(tenantA, BASE_TIME.plusHours(1)));
        repository.save(createAppointment(tenantB, BASE_TIME.plusHours(2)));

        // When
        List<Appointment> tenantAData = repository.findByTenantId(tenantA);
        List<Appointment> tenantBData = repository.findByTenantId(tenantB);

        // Then
        assertThat(tenantAData).hasSize(2);
        assertThat(tenantBData).hasSize(1);
        assertThat(tenantAData).allMatch(a -> a.getTenantId().equals(tenantA));
        assertThat(tenantBData).allMatch(a -> a.getTenantId().equals(tenantB));
    }

    // Helper methods

    private Appointment createAppointment(UUID tenantId, LocalDateTime startTime) {
        return Appointment.create(
                tenantId,
                UUID.randomUUID(),
                ServiceType.of("Test Service", 60),
                TimeSlot.of(startTime, 60),
                "Test Customer",
                "+48000000000",
                "phone-idx",
                "test@example.com",
                null
        );
    }
}
