package com.worksphere.secretary.booking.domain.service;

import com.worksphere.secretary.booking.domain.model.Appointment;
import com.worksphere.secretary.booking.domain.model.ServiceType;
import com.worksphere.secretary.booking.domain.model.TimeSlot;
import com.worksphere.secretary.booking.infrastructure.security.BlindIndexService;
import com.worksphere.secretary.domain.core.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    @Mock
    private AvailabilityChecker availabilityChecker;

    @Mock
    private ReschedulingPolicy reschedulingPolicy;

    @Mock
    private BlindIndexService blindIndexService;

    private BookingService bookingService;

    private UUID tenantId;
    private UUID customerId;
    private ServiceType serviceType;
    private TimeSlot timeSlot;

    @BeforeEach
    void setUp() {
        lenient().when(blindIndexService.compute(any())).thenAnswer(inv -> inv.getArgument(0));
        bookingService = new BookingService(availabilityChecker, reschedulingPolicy, blindIndexService);
        tenantId = UUID.randomUUID();
        customerId = UUID.randomUUID();
        serviceType = ServiceType.of("Haircut", 30);
        timeSlot = TimeSlot.of(LocalDateTime.now().plusDays(1), 30);
    }

    @Test
    @DisplayName("should create appointment when slot is available and within business hours")
    void shouldCreateAppointmentWhenSlotAvailable() {
        when(availabilityChecker.isAvailable(tenantId, timeSlot, serviceType)).thenReturn(true);
        when(availabilityChecker.isWithinBusinessHours(tenantId, timeSlot)).thenReturn(true);

        Result<Appointment> result = bookingService.createAppointment(
                tenantId, customerId, serviceType, timeSlot,
                "John Doe", "+48123456789", "john@example.com", "call-123"
        );

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isPresent();
        Appointment appointment = result.getValue().get();
        assertThat(appointment.getTenantId()).isEqualTo(tenantId);
        assertThat(appointment.getCustomerId()).isEqualTo(customerId);
        assertThat(appointment.getServiceType()).isEqualTo(serviceType);
        assertThat(appointment.getTimeSlot()).isEqualTo(timeSlot);
    }

    @Test
    @DisplayName("should return failure when slot is not available")
    void shouldReturnFailureWhenSlotNotAvailable() {
        when(availabilityChecker.isAvailable(tenantId, timeSlot, serviceType)).thenReturn(false);

        Result<Appointment> result = bookingService.createAppointment(
                tenantId, customerId, serviceType, timeSlot,
                "John Doe", "+48123456789", "john@example.com", null
        );

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent();
        assertThat(result.getError().get()).contains("not available");
    }

    @Test
    @DisplayName("should return failure when slot is outside business hours")
    void shouldReturnFailureWhenOutsideBusinessHours() {
        when(availabilityChecker.isAvailable(tenantId, timeSlot, serviceType)).thenReturn(true);
        when(availabilityChecker.isWithinBusinessHours(tenantId, timeSlot)).thenReturn(false);

        Result<Appointment> result = bookingService.createAppointment(
                tenantId, customerId, serviceType, timeSlot,
                "John Doe", "+48123456789", "john@example.com", null
        );

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent();
        assertThat(result.getError().get()).contains("outside business hours");
    }

    @Test
    @DisplayName("should reschedule appointment when policy allows")
    void shouldRescheduleAppointmentWhenPolicyAllows() {
        Appointment appointment = Appointment.create(
                tenantId, customerId, serviceType, timeSlot,
                "John Doe", "+48123456789", "phone-idx", "john@example.com", null
        );
        TimeSlot newSlot = TimeSlot.of(LocalDateTime.now().plusDays(3), 30);
        when(reschedulingPolicy.validateReschedule(appointment, newSlot, availabilityChecker))
                .thenReturn(Result.success(null));

        Result<Appointment> result = bookingService.rescheduleAppointment(appointment, newSlot);

        assertThat(result.isSuccess()).isTrue();

        assertThat(result.getValue()).isPresent();
        assertThat(result.getValue().get().getTimeSlot()).isEqualTo(newSlot);
    }

    @Test
    @DisplayName("should return failure when rescheduling policy rejects")
    void shouldReturnFailureWhenReschedulingPolicyRejects() {
        Appointment appointment = Appointment.create(
                tenantId, customerId, serviceType, timeSlot,
                "John Doe", "+48123456789", "phone-idx", "john@example.com", null
        );
        TimeSlot newSlot = TimeSlot.of(LocalDateTime.now().plusDays(3), 30);
        when(reschedulingPolicy.validateReschedule(appointment, newSlot, availabilityChecker))
                .thenReturn(Result.failure("Rescheduling not allowed"));

        Result<Appointment> result = bookingService.rescheduleAppointment(appointment, newSlot);

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent();
    }

    @Test
    @DisplayName("should delegate findAvailableSlots to AvailabilityChecker")
    void shouldDelegateFindAvailableSlotsToAvailabilityChecker() {
        LocalDate date = LocalDate.now().plusDays(1);
        List<TimeSlot> expectedSlots = List.of(
                TimeSlot.of(LocalDateTime.now().plusDays(1).withHour(9), 30),
                TimeSlot.of(LocalDateTime.now().plusDays(1).withHour(10), 30)
        );
        when(availabilityChecker.getAvailableSlots(tenantId, date, serviceType)).thenReturn(expectedSlots);

        List<TimeSlot> result = bookingService.findAvailableSlots(tenantId, date, serviceType);

        assertThat(result).isEqualTo(expectedSlots);
        verify(availabilityChecker).getAvailableSlots(tenantId, date, serviceType);
    }

    @Test
    @DisplayName("should return false from canReschedule when policy blocks")
    void shouldReturnFalseWhenPolicyBlocksReschedule() {
        Appointment appointment = Appointment.create(
                tenantId, customerId, serviceType, timeSlot,
                "John Doe", "+48123456789", "phone-idx", "john@example.com", null
        );
        when(reschedulingPolicy.canBeRescheduled(appointment)).thenReturn(false);

        boolean result = bookingService.canReschedule(appointment);

        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("should return true from canReschedule when policy allows")
    void shouldReturnTrueWhenPolicyAllowsReschedule() {
        Appointment appointment = Appointment.create(
                tenantId, customerId, serviceType, timeSlot,
                "John Doe", "+48123456789", "phone-idx", "john@example.com", null
        );
        when(reschedulingPolicy.canBeRescheduled(appointment)).thenReturn(true);

        boolean result = bookingService.canReschedule(appointment);

        assertThat(result).isTrue();
    }
}
