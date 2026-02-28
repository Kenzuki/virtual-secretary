package com.worksphere.secretary.booking.application;

import com.worksphere.secretary.booking.application.command.*;
import com.worksphere.secretary.booking.application.query.AppointmentQueryService;
import com.worksphere.secretary.booking.domain.model.Appointment;
import com.worksphere.secretary.booking.domain.model.AppointmentStatus;
import com.worksphere.secretary.booking.domain.model.ServiceType;
import com.worksphere.secretary.booking.domain.model.TimeSlot;
import com.worksphere.secretary.booking.domain.service.BookingService;
import com.worksphere.secretary.domain.core.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookingApplicationServiceTest {

    @Mock
    private BookingCommandHandler commandHandler;

    @Mock
    private AppointmentQueryService queryService;

    @Mock
    private BookingService bookingService;

    private BookingApplicationService service;

    private UUID tenantId;
    private UUID appointmentId;
    private Appointment appointment;
    private TimeSlot timeSlot;
    private ServiceType serviceType;

    @BeforeEach
    void setUp() {
        service = new BookingApplicationService(commandHandler, queryService, bookingService);
        tenantId = UUID.randomUUID();
        appointmentId = UUID.randomUUID();
        serviceType = ServiceType.of("Haircut", 30);
        timeSlot = TimeSlot.of(LocalDateTime.now().plusDays(1), 30);
        appointment = Appointment.create(
                tenantId, UUID.randomUUID(), serviceType, timeSlot,
                "John Doe", "+48123456789", "phone-idx", "john@example.com", null
        );
    }

    @Test
    @DisplayName("createBooking should delegate to command handler")
    void createBookingShouldDelegateToCommandHandler() {
        CreateBookingCommand command = new CreateBookingCommand(
                tenantId, UUID.randomUUID(), serviceType, timeSlot,
                "John Doe", "+48123456789", "john@example.com", null
        );
        when(commandHandler.handle(command)).thenReturn(Result.success(appointment));

        Result<Appointment> result = service.createBooking(command);

        assertThat(result.isSuccess()).isTrue();
        verify(commandHandler).handle(command);
    }

    @Test
    @DisplayName("rescheduleBooking should delegate to command handler")
    void rescheduleBookingShouldDelegateToCommandHandler() {
        TimeSlot newSlot = TimeSlot.of(LocalDateTime.now().plusDays(3), 30);
        RescheduleBookingCommand command = new RescheduleBookingCommand(tenantId, appointmentId, newSlot);
        when(commandHandler.handle(command)).thenReturn(Result.success(appointment));

        Result<Appointment> result = service.rescheduleBooking(command);

        assertThat(result.isSuccess()).isTrue();
        verify(commandHandler).handle(command);
    }

    @Test
    @DisplayName("cancelBooking should delegate to command handler")
    void cancelBookingShouldDelegateToCommandHandler() {
        CancelBookingCommand command = new CancelBookingCommand(tenantId, appointmentId, "Customer request");
        when(commandHandler.handle(command)).thenReturn(Result.success(appointment));

        Result<Appointment> result = service.cancelBooking(command);

        assertThat(result.isSuccess()).isTrue();
        verify(commandHandler).handle(command);
    }

    @Test
    @DisplayName("confirmBooking should delegate to command handler")
    void confirmBookingShouldDelegateToCommandHandler() {
        ConfirmBookingCommand command = new ConfirmBookingCommand(tenantId, appointmentId);
        when(commandHandler.handle(command)).thenReturn(Result.success(appointment));

        Result<Appointment> result = service.confirmBooking(command);

        assertThat(result.isSuccess()).isTrue();
        verify(commandHandler).handle(command);
    }

    @Test
    @DisplayName("findAppointmentById should return found appointment")
    void findAppointmentByIdShouldReturnFound() {
        when(queryService.findById(tenantId, appointmentId)).thenReturn(Optional.of(appointment));

        Optional<Appointment> result = service.findAppointmentById(tenantId, appointmentId);

        assertThat(result).isPresent();
        verify(queryService).findById(tenantId, appointmentId);
    }

    @Test
    @DisplayName("findAppointmentById should return empty when not found")
    void findAppointmentByIdShouldReturnEmptyWhenNotFound() {
        when(queryService.findById(tenantId, appointmentId)).thenReturn(Optional.empty());

        Optional<Appointment> result = service.findAppointmentById(tenantId, appointmentId);

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("findAppointmentsByTenant should delegate to query service")
    void findAppointmentsByTenantShouldDelegate() {
        Pageable pageable = Pageable.ofSize(10);
        Page<Appointment> page = new PageImpl<>(List.of(appointment));
        when(queryService.findByTenantId(tenantId, pageable)).thenReturn(page);

        Page<Appointment> result = service.findAppointmentsByTenant(tenantId, pageable);

        assertThat(result.getContent()).hasSize(1);
        verify(queryService).findByTenantId(tenantId, pageable);
    }

    @Test
    @DisplayName("findUpcomingAppointments should delegate to query service")
    void findUpcomingAppointmentsShouldDelegate() {
        Pageable pageable = Pageable.ofSize(10);
        LocalDateTime from = LocalDateTime.now();
        Page<Appointment> page = new PageImpl<>(List.of(appointment));
        when(queryService.findUpcomingAppointments(tenantId, from, pageable)).thenReturn(page);

        Page<Appointment> result = service.findUpcomingAppointments(tenantId, from, pageable);

        assertThat(result.getContent()).hasSize(1);
        verify(queryService).findUpcomingAppointments(tenantId, from, pageable);
    }

    @Test
    @DisplayName("findAvailableSlots should delegate to BookingService")
    void findAvailableSlotsShouldDelegateToBookingService() {
        LocalDate date = LocalDate.now().plusDays(1);
        List<TimeSlot> slots = List.of(timeSlot);
        when(bookingService.findAvailableSlots(tenantId, date, serviceType)).thenReturn(slots);

        List<TimeSlot> result = service.findAvailableSlots(tenantId, date, serviceType);

        assertThat(result).isEqualTo(slots);
        verify(bookingService).findAvailableSlots(tenantId, date, serviceType);
    }

    @Test
    @DisplayName("canRescheduleAppointment should return false when appointment not found")
    void canRescheduleAppointmentShouldReturnFalseWhenNotFound() {
        when(queryService.findById(tenantId, appointmentId)).thenReturn(Optional.empty());

        boolean result = service.canRescheduleAppointment(tenantId, appointmentId);

        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("canRescheduleAppointment should return result from booking service")
    void canRescheduleAppointmentShouldReturnBookingServiceResult() {
        when(queryService.findById(tenantId, appointmentId)).thenReturn(Optional.of(appointment));
        when(bookingService.canReschedule(appointment)).thenReturn(true);

        boolean result = service.canRescheduleAppointment(tenantId, appointmentId);

        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("countAppointmentsByTenant should delegate to query service")
    void countAppointmentsByTenantShouldDelegate() {
        when(queryService.countByTenantId(tenantId)).thenReturn(5L);

        long count = service.countAppointmentsByTenant(tenantId);

        assertThat(count).isEqualTo(5L);
    }

    @Test
    @DisplayName("countAppointmentsByTenantAndStatus should delegate to query service")
    void countAppointmentsByTenantAndStatusShouldDelegate() {
        when(queryService.countByTenantIdAndStatus(tenantId, AppointmentStatus.SCHEDULED)).thenReturn(3L);

        long count = service.countAppointmentsByTenantAndStatus(tenantId, AppointmentStatus.SCHEDULED);

        assertThat(count).isEqualTo(3L);
    }
}
