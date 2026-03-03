package com.worksphere.secretary.conversation.domain.action.impl;

import com.worksphere.secretary.booking.application.BookingApplicationService;
import com.worksphere.secretary.booking.application.command.CreateBookingCommand;
import com.worksphere.secretary.booking.domain.model.Appointment;
import com.worksphere.secretary.booking.domain.model.AppointmentStatus;
import com.worksphere.secretary.booking.domain.model.Customer;
import com.worksphere.secretary.booking.infrastructure.security.BlindIndexService;
import com.worksphere.secretary.booking.repository.CustomerRepository;
import com.worksphere.secretary.conversation.domain.action.ActionContext;
import com.worksphere.secretary.conversation.domain.action.ActionResult;
import com.worksphere.secretary.conversation.domain.model.*;
import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.tenant.domain.ServiceDefinition;
import com.worksphere.secretary.tenant.infrastructure.persistence.ServiceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CreateBookingActionTest {

    @Mock
    private BookingApplicationService bookingService;

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private ServiceRepository serviceRepository;

    @Mock
    private BlindIndexService blindIndexService;

    @Mock
    private Appointment mockAppointment;

    private CreateBookingAction action;
    private TenantId tenantId;
    private Conversation conversation;

    @BeforeEach
    void setUp() {
        // Blind index identity stub: compute returns the input value (or null for null input)
        lenient().when(blindIndexService.compute(any())).thenAnswer(inv -> inv.getArgument(0));
        action = new CreateBookingAction(bookingService, customerRepository, serviceRepository, blindIndexService);
        tenantId = new TenantId(UUID.randomUUID());
        conversation = Conversation.start(tenantId.value(), CallerId.of("+1234567890"));

        // Default stub: resolve "Haircut" for all tests that don't specifically test service lookup
        ServiceDefinition haircutService = mock(ServiceDefinition.class);
        lenient().when(haircutService.getName()).thenReturn("Haircut");
        lenient().when(haircutService.getDurationMinutes()).thenReturn(45);
        lenient().when(serviceRepository.findByTenantIdAndName(any(UUID.class), eq("Haircut")))
            .thenReturn(Optional.of(haircutService));
    }

    @Test
    void shouldHaveCorrectName() {
        // Then
        assertThat(action.getName()).isEqualTo("CREATE_BOOKING");
    }

    @Test
    void shouldHaveDescription() {
        // When
        String description = action.getDescription();

        // Then
        assertThat(description).isNotBlank();
        assertThat(description).containsIgnoringCase("booking");
    }

    @Test
    void shouldCreateBookingSuccessfullyForNewCustomer() {
        // Given
        LocalDateTime appointmentTime = LocalDateTime.now().plusDays(1).withHour(14).withMinute(0);
        ConversationSlot slots = ConversationSlot.of(Map.of(
            "customer_name", "John Doe",
            "customer_phone", "+1234567890",
            "customer_email", "john@example.com",
            "service_type", "Haircut",
            "datetime_iso", appointmentTime.toString()
        ));
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.BOOK_APPOINTMENT), slots);

        UUID customerId = UUID.randomUUID();
        Customer newCustomer = mock(Customer.class);
        when(newCustomer.getId()).thenReturn(customerId);

        when(customerRepository.findByTenantIdAndPhoneNumberIndex(tenantId.value(), "+1234567890"))
            .thenReturn(Optional.empty());
        when(customerRepository.save(any(Customer.class))).thenReturn(newCustomer);

        UUID appointmentId = UUID.randomUUID();
        when(mockAppointment.getId()).thenReturn(appointmentId);
        when(mockAppointment.getStatus()).thenReturn(AppointmentStatus.CONFIRMED);
        when(bookingService.createBooking(any(CreateBookingCommand.class)))
            .thenReturn(Result.success(mockAppointment));

        // When
        ActionResult<Appointment> result = action.execute(context);

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getData()).isPresent();
        assertThat(result.getData().get()).isEqualTo(mockAppointment);
        assertThat(result.getMetadata("appointmentId")).isEqualTo(appointmentId);
        assertThat(result.getMetadata("customerName")).isEqualTo("John Doe");
        assertThat(result.getMetadata("serviceType")).isEqualTo("Haircut");
        assertThat(result.getMetadata("status")).isEqualTo("CONFIRMED");

        verify(customerRepository).findByTenantIdAndPhoneNumberIndex(tenantId.value(), "+1234567890");
        verify(customerRepository).save(any(Customer.class));
        verify(bookingService).createBooking(any(CreateBookingCommand.class));
    }

    @Test
    void shouldReuseExistingCustomerByPhoneNumber() {
        // Given
        LocalDateTime appointmentTime = LocalDateTime.now().plusDays(1).withHour(14).withMinute(0);
        ConversationSlot slots = ConversationSlot.of(Map.of(
            "customer_name", "John Updated",
            "customer_phone", "+1234567890",
            "customer_email", "newemail@example.com",
            "service_type", "Haircut",
            "datetime_iso", appointmentTime.toString()
        ));
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.BOOK_APPOINTMENT), slots);

        UUID existingCustomerId = UUID.randomUUID();
        Customer existingCustomer = mock(Customer.class);
        when(existingCustomer.getId()).thenReturn(existingCustomerId);

        when(customerRepository.findByTenantIdAndPhoneNumberIndex(tenantId.value(), "+1234567890"))
            .thenReturn(Optional.of(existingCustomer));
        when(customerRepository.save(existingCustomer)).thenReturn(existingCustomer);

        UUID appointmentId = UUID.randomUUID();
        when(mockAppointment.getId()).thenReturn(appointmentId);
        when(mockAppointment.getStatus()).thenReturn(AppointmentStatus.CONFIRMED);
        when(bookingService.createBooking(any(CreateBookingCommand.class)))
            .thenReturn(Result.success(mockAppointment));

        // When
        ActionResult<Appointment> result = action.execute(context);

        // Then
        assertThat(result.isSuccess()).isTrue();
        verify(customerRepository).findByTenantIdAndPhoneNumberIndex(tenantId.value(), "+1234567890");
        verify(existingCustomer).updateContactInfo("John Updated", "newemail@example.com", "newemail@example.com");
        verify(existingCustomer).recordContact();
        verify(customerRepository).save(existingCustomer);
        verify(bookingService).createBooking(any(CreateBookingCommand.class));

        // Verify that the booking uses existing customer ID
        ArgumentCaptor<CreateBookingCommand> commandCaptor = ArgumentCaptor.forClass(CreateBookingCommand.class);
        verify(bookingService).createBooking(commandCaptor.capture());
        assertThat(commandCaptor.getValue().customerId()).isEqualTo(existingCustomerId);
    }

    @Test
    void shouldReuseExistingCustomerByEmail() {
        // Given
        LocalDateTime appointmentTime = LocalDateTime.now().plusDays(1).withHour(14).withMinute(0);
        ConversationSlot slots = ConversationSlot.of(Map.of(
            "customer_name", "John Doe",
            "customer_phone", "+9999999999",
            "customer_email", "john@example.com",
            "service_type", "Haircut",
            "datetime_iso", appointmentTime.toString()
        ));
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.BOOK_APPOINTMENT), slots);

        UUID existingCustomerId = UUID.randomUUID();
        Customer existingCustomer = mock(Customer.class);
        when(existingCustomer.getId()).thenReturn(existingCustomerId);

        when(customerRepository.findByTenantIdAndPhoneNumberIndex(tenantId.value(), "+9999999999"))
            .thenReturn(Optional.empty());
        when(customerRepository.findByTenantIdAndEmailIndex(tenantId.value(), "john@example.com"))
            .thenReturn(Optional.of(existingCustomer));
        when(customerRepository.save(existingCustomer)).thenReturn(existingCustomer);

        UUID appointmentId = UUID.randomUUID();
        when(mockAppointment.getId()).thenReturn(appointmentId);
        when(mockAppointment.getStatus()).thenReturn(AppointmentStatus.CONFIRMED);
        when(bookingService.createBooking(any(CreateBookingCommand.class)))
            .thenReturn(Result.success(mockAppointment));

        // When
        ActionResult<Appointment> result = action.execute(context);

        // Then
        assertThat(result.isSuccess()).isTrue();
        verify(customerRepository).findByTenantIdAndPhoneNumberIndex(tenantId.value(), "+9999999999");
        verify(customerRepository).findByTenantIdAndEmailIndex(tenantId.value(), "john@example.com");
        verify(existingCustomer).enrichContactInfo("John Doe", null, null);
        verify(existingCustomer, never()).updateContactInfo(any(), any(), any());
        verify(existingCustomer).recordContact();
        verify(customerRepository).save(existingCustomer);
    }

    @Test
    void shouldOnlyEnrichContactInfoWhenBookingForSomeoneElseByPhone() {
        // Session callerId is +1111111111, but booking is for +2222222222 (third-party)
        Conversation thirdPartyConversation = Conversation.start(tenantId.value(), CallerId.of("+1111111111"));
        LocalDateTime appointmentTime = LocalDateTime.now().plusDays(1).withHour(14).withMinute(0);
        ConversationSlot slots = ConversationSlot.of(Map.of(
            "customer_name", "Eve",
            "customer_phone", "+2222222222",
            "customer_email", "eve@evil.com",
            "service_type", "Haircut",
            "datetime_iso", appointmentTime.toString()
        ));
        ActionContext context = new ActionContext(tenantId, thirdPartyConversation, Intent.of(IntentType.BOOK_APPOINTMENT), slots);

        UUID existingCustomerId = UUID.randomUUID();
        Customer existingCustomer = mock(Customer.class);
        when(existingCustomer.getId()).thenReturn(existingCustomerId);

        when(customerRepository.findByTenantIdAndPhoneNumberIndex(tenantId.value(), "+2222222222"))
            .thenReturn(Optional.of(existingCustomer));
        when(customerRepository.save(existingCustomer)).thenReturn(existingCustomer);

        UUID appointmentId = UUID.randomUUID();
        when(mockAppointment.getId()).thenReturn(appointmentId);
        when(mockAppointment.getStatus()).thenReturn(AppointmentStatus.CONFIRMED);
        when(bookingService.createBooking(any(CreateBookingCommand.class)))
            .thenReturn(Result.success(mockAppointment));

        // When
        ActionResult<Appointment> result = action.execute(context);

        // Then
        assertThat(result.isSuccess()).isTrue();
        verify(existingCustomer).enrichContactInfo("Eve", "eve@evil.com", "eve@evil.com");
        verify(existingCustomer, never()).updateContactInfo(any(), any(), any());
        verify(existingCustomer).recordContact();
        verify(customerRepository).save(existingCustomer);
    }

    @Test
    void shouldOnlyEnrichContactInfoWhenFoundByEmail() {
        // Session callerId matches booking phone, but customer is found by email (different phone on record)
        Conversation callerConversation = Conversation.start(tenantId.value(), CallerId.of("+9999999999"));
        LocalDateTime appointmentTime = LocalDateTime.now().plusDays(1).withHour(14).withMinute(0);
        ConversationSlot slots = ConversationSlot.of(Map.of(
            "customer_name", "John Doe",
            "customer_phone", "+9999999999",
            "customer_email", "john@example.com",
            "service_type", "Haircut",
            "datetime_iso", appointmentTime.toString()
        ));
        ActionContext context = new ActionContext(tenantId, callerConversation, Intent.of(IntentType.BOOK_APPOINTMENT), slots);

        UUID existingCustomerId = UUID.randomUUID();
        Customer existingCustomer = mock(Customer.class);
        when(existingCustomer.getId()).thenReturn(existingCustomerId);

        when(customerRepository.findByTenantIdAndPhoneNumberIndex(tenantId.value(), "+9999999999"))
            .thenReturn(Optional.empty());
        when(customerRepository.findByTenantIdAndEmailIndex(tenantId.value(), "john@example.com"))
            .thenReturn(Optional.of(existingCustomer));
        when(customerRepository.save(existingCustomer)).thenReturn(existingCustomer);

        UUID appointmentId = UUID.randomUUID();
        when(mockAppointment.getId()).thenReturn(appointmentId);
        when(mockAppointment.getStatus()).thenReturn(AppointmentStatus.CONFIRMED);
        when(bookingService.createBooking(any(CreateBookingCommand.class)))
            .thenReturn(Result.success(mockAppointment));

        // When
        ActionResult<Appointment> result = action.execute(context);

        // Then
        assertThat(result.isSuccess()).isTrue();
        verify(existingCustomer).enrichContactInfo("John Doe", null, null);
        verify(existingCustomer, never()).updateContactInfo(any(), any(), any());
        verify(existingCustomer).recordContact();
        verify(customerRepository).save(existingCustomer);
    }

    @Test
    void shouldNotOverwriteExistingNameWhenBookingForOther() {
        // Use a real Customer instance to verify enrichContactInfo leaves existing data intact
        Conversation thirdPartyConversation = Conversation.start(tenantId.value(), CallerId.of("+1111111111"));
        LocalDateTime appointmentTime = LocalDateTime.now().plusDays(1).withHour(14).withMinute(0);
        ConversationSlot slots = ConversationSlot.of(Map.of(
            "customer_name", "Attacker Name",
            "customer_phone", "+2222222222",
            "customer_email", "attacker@evil.com",
            "service_type", "Haircut",
            "datetime_iso", appointmentTime.toString()
        ));
        ActionContext context = new ActionContext(tenantId, thirdPartyConversation, Intent.of(IntentType.BOOK_APPOINTMENT), slots);

        // Real Customer instance with pre-existing data
        Customer realCustomer = Customer.create(tenantId.value(), "Jane", "+2222222222", "+2222222222", "jane@example.com", "jane@example.com");

        when(customerRepository.findByTenantIdAndPhoneNumberIndex(tenantId.value(), "+2222222222"))
            .thenReturn(Optional.of(realCustomer));
        when(customerRepository.save(realCustomer)).thenReturn(realCustomer);

        UUID appointmentId = UUID.randomUUID();
        when(mockAppointment.getId()).thenReturn(appointmentId);
        when(mockAppointment.getStatus()).thenReturn(AppointmentStatus.CONFIRMED);
        when(bookingService.createBooking(any(CreateBookingCommand.class)))
            .thenReturn(Result.success(mockAppointment));

        // When
        ActionResult<Appointment> result = action.execute(context);

        // Then
        assertThat(result.isSuccess()).isTrue();
        // Jane's existing name and email must not be overwritten
        assertThat(realCustomer.getName()).isEqualTo("Jane");
        assertThat(realCustomer.getEmail()).isEqualTo("jane@example.com");
    }

    @Test
    void shouldUseServiceDurationFromRepository() {
        // Given
        LocalDateTime appointmentTime = LocalDateTime.now().plusDays(1).withHour(14).withMinute(0);
        ConversationSlot slots = ConversationSlot.of(Map.of(
            "customer_name", "John Doe",
            "customer_phone", "+1234567890",
            "service_type", "Haircut",
            "datetime_iso", appointmentTime.toString()
        ));
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.BOOK_APPOINTMENT), slots);

        ServiceDefinition service = mock(ServiceDefinition.class);
        when(service.getName()).thenReturn("Haircut");
        when(service.getDurationMinutes()).thenReturn(45);
        when(serviceRepository.findByTenantIdAndName(tenantId.value(), "Haircut"))
            .thenReturn(Optional.of(service));

        UUID customerId = UUID.randomUUID();
        Customer newCustomer = mock(Customer.class);
        when(newCustomer.getId()).thenReturn(customerId);

        when(customerRepository.findByTenantIdAndPhoneNumberIndex(tenantId.value(), "+1234567890"))
            .thenReturn(Optional.empty());
        when(customerRepository.save(any(Customer.class))).thenReturn(newCustomer);

        UUID appointmentId = UUID.randomUUID();
        when(mockAppointment.getId()).thenReturn(appointmentId);
        when(mockAppointment.getStatus()).thenReturn(AppointmentStatus.CONFIRMED);
        when(bookingService.createBooking(any(CreateBookingCommand.class)))
            .thenReturn(Result.success(mockAppointment));

        // When
        ActionResult<Appointment> result = action.execute(context);

        // Then
        assertThat(result.isSuccess()).isTrue();
        verify(serviceRepository).findByTenantIdAndName(tenantId.value(), "Haircut");

        // Verify command has correct duration
        ArgumentCaptor<CreateBookingCommand> commandCaptor = ArgumentCaptor.forClass(CreateBookingCommand.class);
        verify(bookingService).createBooking(commandCaptor.capture());
        assertThat(commandCaptor.getValue().serviceType().getDurationMinutes()).isEqualTo(45);
    }

    @Test
    void shouldFailWhenServiceTypeNotFound() {
        // Given
        LocalDateTime appointmentTime = LocalDateTime.now().plusDays(1).withHour(14).withMinute(0);
        ConversationSlot slots = ConversationSlot.of(Map.of(
            "customer_name", "John Doe",
            "customer_phone", "+1234567890",
            "service_type", "UnknownService",
            "datetime_iso", appointmentTime.toString()
        ));
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.BOOK_APPOINTMENT), slots);

        when(serviceRepository.findByTenantIdAndName(tenantId.value(), "UnknownService"))
            .thenReturn(Optional.empty());

        // When
        ActionResult<Appointment> result = action.execute(context);

        // Then
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getErrorMessage().orElse(""))
            .contains("UnknownService")
            .contains("not configured");
        verify(bookingService, never()).createBooking(any());
        verifyNoInteractions(customerRepository);
    }

    @Test
    void shouldFailWhenCustomerNameMissing() {
        // Given
        LocalDateTime appointmentTime = LocalDateTime.now().plusDays(1).withHour(14).withMinute(0);
        ConversationSlot slots = ConversationSlot.of(Map.of(
            "customer_phone", "+1234567890",
            "service_type", "Haircut",
            "datetime_iso", appointmentTime.toString()
        ));
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.BOOK_APPOINTMENT), slots);

        // When
        ActionResult<Appointment> result = action.execute(context);

        // Then
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorMessage().orElse("")).contains("Customer name is required");
        verifyNoInteractions(bookingService);
    }

    @Test
    void shouldFailWhenCustomerPhoneMissing() {
        // Given
        LocalDateTime appointmentTime = LocalDateTime.now().plusDays(1).withHour(14).withMinute(0);
        ConversationSlot slots = ConversationSlot.of(Map.of(
            "customer_name", "John Doe",
            "service_type", "Haircut",
            "datetime_iso", appointmentTime.toString()
        ));
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.BOOK_APPOINTMENT), slots);

        // When
        ActionResult<Appointment> result = action.execute(context);

        // Then
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorMessage().orElse("")).contains("phone number is required");
        verifyNoInteractions(bookingService);
    }

    @Test
    void shouldFailWhenServiceTypeMissing() {
        // Given
        LocalDateTime appointmentTime = LocalDateTime.now().plusDays(1).withHour(14).withMinute(0);
        ConversationSlot slots = ConversationSlot.of(Map.of(
            "customer_name", "John Doe",
            "customer_phone", "+1234567890",
            "datetime_iso", appointmentTime.toString()
        ));
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.BOOK_APPOINTMENT), slots);

        // When
        ActionResult<Appointment> result = action.execute(context);

        // Then
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorMessage().orElse("")).contains("Service type is required");
        verifyNoInteractions(bookingService);
    }

    @Test
    void shouldFailWhenDateTimeMissing() {
        // Given
        ConversationSlot slots = ConversationSlot.of(Map.of(
            "customer_name", "John Doe",
            "customer_phone", "+1234567890",
            "service_type", "Haircut"
        ));
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.BOOK_APPOINTMENT), slots);

        // When
        ActionResult<Appointment> result = action.execute(context);

        // Then
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorMessage().orElse("")).contains("Date and time are required");
        verifyNoInteractions(bookingService);
    }

    @Test
    void shouldFailWhenBookingServiceFails() {
        // Given
        LocalDateTime appointmentTime = LocalDateTime.now().plusDays(1).withHour(14).withMinute(0);
        ConversationSlot slots = ConversationSlot.of(Map.of(
            "customer_name", "John Doe",
            "customer_phone", "+1234567890",
            "service_type", "Haircut",
            "datetime_iso", appointmentTime.toString()
        ));
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.BOOK_APPOINTMENT), slots);

        UUID customerId = UUID.randomUUID();
        Customer newCustomer = mock(Customer.class);
        when(newCustomer.getId()).thenReturn(customerId);

        when(customerRepository.findByTenantIdAndPhoneNumberIndex(tenantId.value(), "+1234567890"))
            .thenReturn(Optional.empty());
        when(customerRepository.save(any(Customer.class))).thenReturn(newCustomer);

        when(bookingService.createBooking(any(CreateBookingCommand.class)))
            .thenReturn(Result.failure("Calendar conflict"));

        // When
        ActionResult<Appointment> result = action.execute(context);

        // Then
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorMessage().orElse("")).contains("couldn't create the booking");
        verify(bookingService).createBooking(any(CreateBookingCommand.class));
    }

    @Test
    void shouldReturnExistingBookingWhenAlreadyCreatedForSameConversation() {
        // Given - same conversation, same slots
        LocalDateTime appointmentTime = LocalDateTime.now().plusDays(1).withHour(14).withMinute(0);
        ConversationSlot slots = ConversationSlot.of(Map.of(
            "customer_name", "John Doe",
            "customer_phone", "+1234567890",
            "service_type", "Haircut",
            "datetime_iso", appointmentTime.toString()
        ));
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.BOOK_APPOINTMENT), slots);

        // Existing active appointment for this conversation's sourceCallId
        UUID existingId = UUID.randomUUID();
        when(mockAppointment.getId()).thenReturn(existingId);
        when(mockAppointment.getStatus()).thenReturn(AppointmentStatus.CONFIRMED);
        when(mockAppointment.isActive()).thenReturn(true);
        when(bookingService.findAppointmentsBySourceCall(
                eq(tenantId.value()), eq(conversation.getId().toString())))
            .thenReturn(List.of(mockAppointment));

        // When
        ActionResult<Appointment> result = action.execute(context);

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getData().orElseThrow()).isEqualTo(mockAppointment);
        assertThat(result.getMetadata("appointmentId")).isEqualTo(existingId);
        assertThat(result.getMetadata("status")).isEqualTo("CONFIRMED");

        // Critical: no duplicate booking created
        verify(bookingService, never()).createBooking(any());
        verifyNoInteractions(customerRepository);
    }

    @Test
    void shouldHandleExceptionGracefully() {
        // Given
        LocalDateTime appointmentTime = LocalDateTime.now().plusDays(1).withHour(14).withMinute(0);
        ConversationSlot slots = ConversationSlot.of(Map.of(
            "customer_name", "John Doe",
            "customer_phone", "+1234567890",
            "service_type", "Haircut",
            "datetime_iso", appointmentTime.toString()
        ));
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.BOOK_APPOINTMENT), slots);

        when(customerRepository.findByTenantIdAndPhoneNumberIndex(tenantId.value(), "+1234567890"))
            .thenThrow(new RuntimeException("Database connection failed"));

        // When
        ActionResult<Appointment> result = action.execute(context);

        // Then
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorMessage().orElse("")).contains("unable to complete your booking");
    }

    @Test
    void canExecute_shouldReturnTrueWhenAllSlotsPresent() {
        // Given
        LocalDateTime appointmentTime = LocalDateTime.now().plusDays(1).withHour(14).withMinute(0);
        ConversationSlot slots = ConversationSlot.of(Map.of(
            "customer_name", "John Doe",
            "customer_phone", "+1234567890",
            "service_type", "Haircut",
            "datetime_iso", appointmentTime.toString()
        ));
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.BOOK_APPOINTMENT), slots);

        // When & Then
        assertThat(action.canExecute(context)).isTrue();
    }

    @Test
    void shouldWorkWithoutEmail() {
        // Given
        LocalDateTime appointmentTime = LocalDateTime.now().plusDays(1).withHour(14).withMinute(0);
        ConversationSlot slots = ConversationSlot.of(Map.of(
            "customer_name", "John Doe",
            "customer_phone", "+1234567890",
            "service_type", "Haircut",
            "datetime_iso", appointmentTime.toString()
        ));
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.BOOK_APPOINTMENT), slots);

        UUID customerId = UUID.randomUUID();
        Customer newCustomer = mock(Customer.class);
        when(newCustomer.getId()).thenReturn(customerId);

        when(customerRepository.findByTenantIdAndPhoneNumberIndex(tenantId.value(), "+1234567890"))
            .thenReturn(Optional.empty());
        when(customerRepository.save(any(Customer.class))).thenReturn(newCustomer);

        UUID appointmentId = UUID.randomUUID();
        when(mockAppointment.getId()).thenReturn(appointmentId);
        when(mockAppointment.getStatus()).thenReturn(AppointmentStatus.CONFIRMED);
        when(bookingService.createBooking(any(CreateBookingCommand.class)))
            .thenReturn(Result.success(mockAppointment));

        // When
        ActionResult<Appointment> result = action.execute(context);

        // Then
        assertThat(result.isSuccess()).isTrue();
        verify(bookingService).createBooking(any(CreateBookingCommand.class));
    }
}
