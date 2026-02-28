package com.worksphere.secretary.booking.domain.model;

import com.worksphere.secretary.booking.domain.event.AppointmentCancelled;
import com.worksphere.secretary.booking.domain.event.AppointmentCompleted;
import com.worksphere.secretary.booking.domain.event.AppointmentConfirmed;
import com.worksphere.secretary.booking.domain.event.AppointmentCreated;
import com.worksphere.secretary.booking.domain.event.AppointmentRescheduled;
import com.worksphere.secretary.domain.core.DomainEvent;
import com.worksphere.secretary.domain.core.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AppointmentTest {

    private UUID tenantId;
    private UUID customerId;
    private ServiceType serviceType;
    private TimeSlot timeSlot;

    @BeforeEach
    void setUp() {
        tenantId = UUID.randomUUID();
        customerId = UUID.randomUUID();
        serviceType = ServiceType.of("Haircut", 30);
        timeSlot = TimeSlot.of(LocalDateTime.now().plusDays(1), 30);
    }

    @Test
    @DisplayName("should create appointment with SCHEDULED status")
    void shouldCreateAppointmentWithScheduledStatus() {
        Appointment appointment = createAppointment();

        assertThat(appointment.getId()).isNotNull();
        assertThat(appointment.getTenantId()).isEqualTo(tenantId);
        assertThat(appointment.getCustomerId()).isEqualTo(customerId);
        assertThat(appointment.getServiceType()).isEqualTo(serviceType);
        assertThat(appointment.getTimeSlot()).isEqualTo(timeSlot);
        assertThat(appointment.getStatus()).isEqualTo(AppointmentStatus.SCHEDULED);
        assertThat(appointment.getCreatedAt()).isNotNull();
        assertThat(appointment.getUpdatedAt()).isNotNull();
    }

    @Test
    @DisplayName("should register AppointmentCreated event on creation")
    void shouldRegisterAppointmentCreatedEvent() {
        Appointment appointment = createAppointment();

        List<DomainEvent> events = appointment.getDomainEvents();
        assertThat(events).hasSize(1);
        assertThat(events.getFirst()).isInstanceOf(AppointmentCreated.class);
    }

    @Test
    @DisplayName("should confirm appointment successfully")
    void shouldConfirmAppointment() {
        Appointment appointment = createAppointment();
        appointment.clearDomainEvents();

        Result<Appointment> result = appointment.confirm();

        assertThat(result.isSuccess()).isTrue();
        assertThat(appointment.getStatus()).isEqualTo(AppointmentStatus.CONFIRMED);
        assertThat(appointment.getDomainEvents().getFirst()).isInstanceOf(AppointmentConfirmed.class);
    }

    @Test
    @DisplayName("should fail confirm from CANCELLED status")
    void shouldFailConfirmFromCancelled() {
        Appointment appointment = createAppointment();
        appointment.cancel("test");

        Result<Appointment> result = appointment.confirm();

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent();
    }

    @Test
    @DisplayName("should fail confirm from COMPLETED status")
    void shouldFailConfirmFromCompleted() {
        Appointment appointment = createAppointment();
        appointment.confirm();
        appointment.complete();

        Result<Appointment> result = appointment.confirm();

        assertThat(result.isFailure()).isTrue();
    }

    @Test
    @DisplayName("should fail confirm from NO_SHOW status")
    void shouldFailConfirmFromNoShow() {
        Appointment appointment = createAppointment();
        appointment.markNoShow();

        Result<Appointment> result = appointment.confirm();

        assertThat(result.isFailure()).isTrue();
    }

    @Test
    @DisplayName("should reschedule appointment successfully")
    void shouldRescheduleAppointment() {
        Appointment appointment = createAppointment();
        TimeSlot newSlot = TimeSlot.of(LocalDateTime.now().plusDays(2), 30);
        appointment.clearDomainEvents();

        Result<Appointment> result = appointment.reschedule(newSlot);

        assertThat(result.isSuccess()).isTrue();
        assertThat(appointment.getStatus()).isEqualTo(AppointmentStatus.RESCHEDULED);
        assertThat(appointment.getTimeSlot()).isEqualTo(newSlot);
        assertThat(appointment.getDomainEvents().getFirst()).isInstanceOf(AppointmentRescheduled.class);
    }

    @Test
    @DisplayName("should fail reschedule from CANCELLED status")
    void shouldFailRescheduleFromCancelled() {
        Appointment appointment = createAppointment();
        appointment.cancel("test");

        Result<Appointment> result = appointment.reschedule(TimeSlot.of(LocalDateTime.now().plusDays(3), 30));

        assertThat(result.isFailure()).isTrue();

        assertThat(result.getError()).isPresent();
        assertThat(result.getError().get()).contains("Cannot reschedule a cancelled");
    }

    @Test
    @DisplayName("should fail reschedule from COMPLETED status")
    void shouldFailRescheduleFromCompleted() {
        Appointment appointment = createAppointment();
        appointment.confirm();
        appointment.complete();

        Result<Appointment> result = appointment.reschedule(TimeSlot.of(LocalDateTime.now().plusDays(3), 30));

        assertThat(result.isFailure()).isTrue();
    }

    @Test
    @DisplayName("should fail reschedule from NO_SHOW status")
    void shouldFailRescheduleFromNoShow() {
        Appointment appointment = createAppointment();
        appointment.markNoShow();

        Result<Appointment> result = appointment.reschedule(TimeSlot.of(LocalDateTime.now().plusDays(3), 30));

        assertThat(result.isFailure()).isTrue();
    }

    @Test
    @DisplayName("should cancel appointment successfully")
    void shouldCancelAppointment() {
        Appointment appointment = createAppointment();
        appointment.clearDomainEvents();

        Result<Appointment> result = appointment.cancel("Customer requested");

        assertThat(result.isSuccess()).isTrue();
        assertThat(appointment.getStatus()).isEqualTo(AppointmentStatus.CANCELLED);
        assertThat(appointment.getCancellationReason()).isEqualTo("Customer requested");
        assertThat(appointment.getDomainEvents().getFirst()).isInstanceOf(AppointmentCancelled.class);
    }

    @Test
    @DisplayName("should fail cancel from CANCELLED status")
    void shouldFailCancelAlreadyCancelled() {
        Appointment appointment = createAppointment();
        appointment.cancel("first reason");

        Result<Appointment> result = appointment.cancel("second reason");

        assertThat(result.isFailure()).isTrue();

        assertThat(result.getError()).isPresent();
        assertThat(result.getError().get()).contains("already cancelled");
    }

    @Test
    @DisplayName("should fail cancel from COMPLETED status")
    void shouldFailCancelFromCompleted() {
        Appointment appointment = createAppointment();
        appointment.confirm();
        appointment.complete();

        Result<Appointment> result = appointment.cancel("too late");

        assertThat(result.isFailure()).isTrue();
    }

    @Test
    @DisplayName("should complete appointment successfully")
    void shouldCompleteAppointment() {
        Appointment appointment = createAppointment();
        appointment.confirm();
        appointment.clearDomainEvents();

        Result<Appointment> result = appointment.complete();

        assertThat(result.isSuccess()).isTrue();
        assertThat(appointment.getStatus()).isEqualTo(AppointmentStatus.COMPLETED);
        assertThat(appointment.getDomainEvents().getFirst()).isInstanceOf(AppointmentCompleted.class);
    }

    @Test
    @DisplayName("should fail complete from CANCELLED status")
    void shouldFailCompleteFromCancelled() {
        Appointment appointment = createAppointment();
        appointment.cancel("test");

        Result<Appointment> result = appointment.complete();

        assertThat(result.isFailure()).isTrue();
    }

    @Test
    @DisplayName("should fail complete from already COMPLETED status")
    void shouldFailCompleteAlreadyCompleted() {
        Appointment appointment = createAppointment();
        appointment.confirm();
        appointment.complete();

        Result<Appointment> result = appointment.complete();

        assertThat(result.isFailure()).isTrue();

        assertThat(result.getError()).isPresent();
        assertThat(result.getError().get()).contains("already completed");
    }

    @Test
    @DisplayName("should mark as no-show successfully")
    void shouldMarkAsNoShow() {
        Appointment appointment = createAppointment();

        Result<Appointment> result = appointment.markNoShow();

        assertThat(result.isSuccess()).isTrue();
        assertThat(appointment.getStatus()).isEqualTo(AppointmentStatus.NO_SHOW);
    }

    @Test
    @DisplayName("should fail markNoShow from CANCELLED status")
    void shouldFailMarkNoShowFromCancelled() {
        Appointment appointment = createAppointment();
        appointment.cancel("test");

        Result<Appointment> result = appointment.markNoShow();

        assertThat(result.isFailure()).isTrue();
    }

    @Test
    @DisplayName("should fail markNoShow from COMPLETED status")
    void shouldFailMarkNoShowFromCompleted() {
        Appointment appointment = createAppointment();
        appointment.confirm();
        appointment.complete();

        Result<Appointment> result = appointment.markNoShow();

        assertThat(result.isFailure()).isTrue();
    }

    @Test
    @DisplayName("should fail markNoShow from already NO_SHOW status")
    void shouldFailMarkNoShowAlreadyNoShow() {
        Appointment appointment = createAppointment();
        appointment.markNoShow();

        Result<Appointment> result = appointment.markNoShow();

        assertThat(result.isFailure()).isTrue();

        assertThat(result.getError()).isPresent();
        assertThat(result.getError().get()).contains("already marked as no-show");
    }

    @Test
    @DisplayName("should be active for SCHEDULED, CONFIRMED, RESCHEDULED statuses")
    void shouldBeActiveForActiveStatuses() {
        Appointment scheduled = createAppointment();
        assertThat(scheduled.isActive()).isTrue();

        Appointment confirmed = createAppointment();
        confirmed.confirm();
        assertThat(confirmed.isActive()).isTrue();

        Appointment rescheduled = createAppointment();
        rescheduled.reschedule(TimeSlot.of(LocalDateTime.now().plusDays(3), 30));
        assertThat(rescheduled.isActive()).isTrue();
    }

    @Test
    @DisplayName("should not be active for terminal statuses")
    void shouldNotBeActiveForTerminalStatuses() {
        Appointment cancelled = createAppointment();
        cancelled.cancel("test");
        assertThat(cancelled.isActive()).isFalse();

        Appointment completed = createAppointment();
        completed.confirm();
        completed.complete();
        assertThat(completed.isActive()).isFalse();

        Appointment noShow = createAppointment();
        noShow.markNoShow();
        assertThat(noShow.isActive()).isFalse();
    }

    @Test
    @DisplayName("should detect past appointment")
    void shouldDetectPastAppointment() {
        TimeSlot pastSlot = TimeSlot.of(LocalDateTime.now().minusDays(1), 30);
        Appointment pastAppointment = Appointment.create(
                tenantId, customerId, serviceType, pastSlot,
                "John", "+48123456789", "phone-idx", "john@example.com", null
        );

        assertThat(pastAppointment.isPast()).isTrue();
        assertThat(pastAppointment.isUpcoming()).isFalse();
    }

    @Test
    @DisplayName("should detect upcoming appointment")
    void shouldDetectUpcomingAppointment() {
        Appointment upcomingAppointment = createAppointment();

        assertThat(upcomingAppointment.isUpcoming()).isTrue();
        assertThat(upcomingAppointment.isPast()).isFalse();
    }

    @Test
    @DisplayName("should set calendar event ID")
    void shouldSetCalendarEventId() {
        Appointment appointment = createAppointment();

        appointment.setCalendarEventId("google-cal-event-123");

        assertThat(appointment.getCalendarEventId()).isEqualTo("google-cal-event-123");
    }

    @Test
    @DisplayName("should update notes")
    void shouldUpdateNotes() {
        Appointment appointment = createAppointment();

        appointment.updateNotes("Customer prefers afternoon");

        assertThat(appointment.getNotes()).isEqualTo("Customer prefers afternoon");
    }

    private Appointment createAppointment() {
        return Appointment.create(
                tenantId,
                customerId,
                serviceType,
                timeSlot,
                "John Doe",
                "+48123456789",
                "phone-idx",
                "john@example.com",
                "call-123"
        );
    }
}
