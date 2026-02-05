package com.worksphere.secretary.conversation.integration;

import com.worksphere.secretary.booking.application.BookingApplicationService;
import com.worksphere.secretary.booking.domain.model.Appointment;
import com.worksphere.secretary.booking.domain.model.Customer;
import com.worksphere.secretary.booking.repository.CustomerRepository;
import com.worksphere.secretary.conversation.domain.action.ActionContext;
import com.worksphere.secretary.conversation.domain.action.ActionResult;
import com.worksphere.secretary.conversation.domain.action.impl.CheckAvailabilityAction;
import com.worksphere.secretary.conversation.domain.action.impl.CreateBookingAction;
import com.worksphere.secretary.conversation.domain.action.impl.LookupFAQAction;
import com.worksphere.secretary.conversation.domain.model.ConversationSlot;
import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.integration.domain.calendar.AvailabilityResult;
import com.worksphere.secretary.integration.domain.calendar.CalendarIntegration;
import com.worksphere.secretary.knowledge.domain.Embedding;
import com.worksphere.secretary.knowledge.domain.EmbeddingService;
import com.worksphere.secretary.knowledge.domain.KnowledgeEntry;
import com.worksphere.secretary.knowledge.domain.KnowledgeSearchService.KnowledgeSearchResult;
import com.worksphere.secretary.knowledge.domain.KnowledgeSearchService;
import com.worksphere.secretary.tenant.domain.ServiceDefinition;
import com.worksphere.secretary.tenant.infrastructure.persistence.ServiceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Integration test for Action implementations.
 * <p>
 * Tests Actions with real repositories to verify:
 * - Service duration lookup from ServiceRepository
 * - Customer find-or-create logic with CustomerRepository
 * - Semantic search with fallback to text search
 * <p>
 * External services (CalendarIntegration, BookingApplicationService, EmbeddingService, etc.)
 * are mocked to focus on repository integration logic.
 */
class ActionIntegrationTest {

    // Real repositories (using in-memory stores)
    private CustomerRepository customerRepository;
    private ServiceRepository serviceRepository;

    // Mocked services
    private CalendarIntegration mockCalendarIntegration;
    private BookingApplicationService mockBookingService;
    private KnowledgeSearchService mockKnowledgeSearchService;
    private EmbeddingService mockEmbeddingService;

    // Actions under test
    private CheckAvailabilityAction checkAvailabilityAction;
    private CreateBookingAction createBookingAction;
    private LookupFAQAction lookupFAQAction;

    // Test data
    private UUID tenantId;
    private Map<UUID, Customer> customerStore;
    private Map<UUID, ServiceDefinition> serviceStore;

    @BeforeEach
    void setUp() {
        // Initialize data stores
        customerStore = new HashMap<>();
        serviceStore = new HashMap<>();
        tenantId = UUID.randomUUID();

        // Setup repositories with mocks
        setupRepositoryMocks();

        // Setup external service mocks
        mockCalendarIntegration = mock(CalendarIntegration.class);
        mockBookingService = mock(BookingApplicationService.class);
        mockKnowledgeSearchService = mock(KnowledgeSearchService.class);
        mockEmbeddingService = mock(EmbeddingService.class);

        // Create actions
        checkAvailabilityAction = new CheckAvailabilityAction(
                mockCalendarIntegration,
                serviceRepository
        );

        createBookingAction = new CreateBookingAction(
                mockBookingService,
                customerRepository,
                serviceRepository
        );

        lookupFAQAction = new LookupFAQAction(
                mockKnowledgeSearchService,
                mockEmbeddingService
        );
    }

    private void setupRepositoryMocks() {
        // CustomerRepository mocks
        customerRepository = mock(CustomerRepository.class);

        when(customerRepository.findByTenantIdAndPhoneNumber(any(UUID.class), any(String.class)))
                .thenAnswer(inv -> {
                    UUID tid = inv.getArgument(0);
                    String phone = inv.getArgument(1);
                    return customerStore.values().stream()
                            .filter(c -> c.getTenantId().equals(tid) && c.getPhoneNumber().equals(phone))
                            .findFirst();
                });

        when(customerRepository.findByTenantIdAndEmail(any(UUID.class), any(String.class)))
                .thenAnswer(inv -> {
                    UUID tid = inv.getArgument(0);
                    String email = inv.getArgument(1);
                    return customerStore.values().stream()
                            .filter(c -> c.getTenantId().equals(tid) && email.equals(c.getEmail()))
                            .findFirst();
                });

        when(customerRepository.save(any(Customer.class))).thenAnswer(inv -> {
            Customer customer = inv.getArgument(0);
            customerStore.put(customer.getId(), customer);
            return customer;
        });

        // ServiceRepository mocks
        serviceRepository = mock(ServiceRepository.class);

        when(serviceRepository.findByTenantIdAndName(any(UUID.class), any(String.class)))
                .thenAnswer(inv -> {
                    UUID tid = inv.getArgument(0);
                    String name = inv.getArgument(1);
                    return serviceStore.values().stream()
                            .filter(s -> s.getTenantId().equals(tid) && s.getName().equalsIgnoreCase(name))
                            .findFirst();
                });

        when(serviceRepository.save(any(ServiceDefinition.class))).thenAnswer(inv -> {
            ServiceDefinition service = inv.getArgument(0);
            serviceStore.put(service.getId(), service);
            return service;
        });
    }

    // ==================== CheckAvailabilityAction Tests ====================

    @Test
    @DisplayName("CheckAvailability: uses service duration from ServiceRepository")
    void testCheckAvailability_UsesServiceDuration() {
        // Given: Service with 30-minute duration exists
        ServiceDefinition haircut = createService(tenantId, "Haircut", 30);
        serviceRepository.save(haircut);

        // Mock calendar to return available
        when(mockCalendarIntegration.checkAvailability(any(), any(), any()))
                .thenReturn(Result.success(AvailabilityResult.available()));

        // Slots with service type
        ConversationSlot slots = ConversationSlot.empty()
                .with(ConversationSlot.DATETIME_ISO, "2026-03-15T14:00:00")
                .with(ConversationSlot.SERVICE_TYPE, "Haircut");

        ActionContext context = new ActionContext(
                TenantId.of(tenantId),
                slots,
                List.of(),
                Map.of()
        );

        // When: Execute availability check
        ActionResult<AvailabilityResult> result = checkAvailabilityAction.execute(context);

        // Then: Action succeeds
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isPresent();

        // Verify calendar was called with 30-minute duration
        verify(mockCalendarIntegration).checkAvailability(
                eq(tenantId),
                any(LocalDateTime.class),
                eq(30)
        );

        // Verify metadata includes service duration
        assertThat(result.getMetadata()).containsEntry("duration_minutes", 30);
    }

    @Test
    @DisplayName("CheckAvailability: uses default duration when service not found")
    void testCheckAvailability_DefaultDuration() {
        // Given: Service does not exist in repository

        // Mock calendar to return available
        when(mockCalendarIntegration.checkAvailability(any(), any(), any()))
                .thenReturn(Result.success(AvailabilityResult.available()));

        // Slots without service type or with unknown service
        ConversationSlot slots = ConversationSlot.empty()
                .with(ConversationSlot.DATETIME_ISO, "2026-03-15T14:00:00");

        ActionContext context = new ActionContext(
                TenantId.of(tenantId),
                slots,
                List.of(),
                Map.of()
        );

        // When: Execute availability check
        ActionResult<AvailabilityResult> result = checkAvailabilityAction.execute(context);

        // Then: Action succeeds with default duration (60 minutes)
        assertThat(result.isSuccess()).isTrue();

        // Verify calendar was called with default duration
        verify(mockCalendarIntegration).checkAvailability(
                eq(tenantId),
                any(LocalDateTime.class),
                eq(60) // DEFAULT_DURATION_MINUTES
        );
    }

    @Test
    @DisplayName("CheckAvailability: handles unavailable time slot")
    void testCheckAvailability_Unavailable() {
        // Given: Calendar returns unavailable
        when(mockCalendarIntegration.checkAvailability(any(), any(), any()))
                .thenReturn(Result.success(AvailabilityResult.unavailable("Slot is booked")));

        ConversationSlot slots = ConversationSlot.empty()
                .with(ConversationSlot.DATETIME_ISO, "2026-03-15T14:00:00");

        ActionContext context = new ActionContext(
                TenantId.of(tenantId),
                slots,
                List.of(),
                Map.of()
        );

        // When: Execute availability check
        ActionResult<AvailabilityResult> result = checkAvailabilityAction.execute(context);

        // Then: Action succeeds but slot is unavailable
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isPresent();
        assertThat(result.getValue().get().isAvailable()).isFalse();
    }

    // ==================== CreateBookingAction Tests ====================

    @Test
    @DisplayName("CreateBooking: finds existing customer by phone number")
    void testCreateBooking_FindsExistingCustomerByPhone() {
        // Given: Customer already exists
        Customer existingCustomer = Customer.create(
                tenantId,
                "John Doe",
                "+1234567890",
                "john@example.com"
        );
        customerRepository.save(existingCustomer);

        // Mock booking service
        Appointment mockAppointment = mock(Appointment.class);
        when(mockAppointment.getId()).thenReturn(UUID.randomUUID());
        when(mockBookingService.createBooking(any())).thenReturn(Result.success(mockAppointment));

        // Slots for booking
        ConversationSlot slots = ConversationSlot.empty()
                .with(ConversationSlot.CUSTOMER_NAME, "John Doe Updated") // Different name
                .with(ConversationSlot.CUSTOMER_PHONE, "+1234567890") // Same phone
                .with(ConversationSlot.CUSTOMER_EMAIL, "newemail@example.com")
                .with(ConversationSlot.SERVICE_TYPE, "Haircut")
                .with(ConversationSlot.DATETIME_ISO, "2026-03-15T14:00:00");

        ActionContext context = new ActionContext(
                TenantId.of(tenantId),
                slots,
                List.of(),
                Map.of()
        );

        // When: Execute booking creation
        ActionResult<Appointment> result = createBookingAction.execute(context);

        // Then: Action succeeds
        assertThat(result.isSuccess()).isTrue();

        // Verify existing customer was found and reused (no new customer created)
        verify(customerRepository).findByTenantIdAndPhoneNumber(tenantId, "+1234567890");
        verify(customerRepository, times(1)).save(any(Customer.class)); // Only for update

        // Customer should be updated with new contact info
        Customer updatedCustomer = customerStore.get(existingCustomer.getId());
        assertThat(updatedCustomer.getName()).isEqualTo("John Doe Updated");
        assertThat(updatedCustomer.getEmail()).isEqualTo("newemail@example.com");
        assertThat(updatedCustomer.getLastContactAt()).isNotNull();
    }

    @Test
    @DisplayName("CreateBooking: creates new customer when not found by phone")
    void testCreateBooking_CreatesNewCustomer() {
        // Given: No existing customer

        // Mock booking service
        Appointment mockAppointment = mock(Appointment.class);
        when(mockAppointment.getId()).thenReturn(UUID.randomUUID());
        when(mockBookingService.createBooking(any())).thenReturn(Result.success(mockAppointment));

        // Slots for new customer
        ConversationSlot slots = ConversationSlot.empty()
                .with(ConversationSlot.CUSTOMER_NAME, "Jane Smith")
                .with(ConversationSlot.CUSTOMER_PHONE, "+9876543210")
                .with(ConversationSlot.CUSTOMER_EMAIL, "jane@example.com")
                .with(ConversationSlot.SERVICE_TYPE, "Massage")
                .with(ConversationSlot.DATETIME_ISO, "2026-03-15T15:00:00");

        ActionContext context = new ActionContext(
                TenantId.of(tenantId),
                slots,
                List.of(),
                Map.of()
        );

        // When: Execute booking creation
        ActionResult<Appointment> result = createBookingAction.execute(context);

        // Then: Action succeeds
        assertThat(result.isSuccess()).isTrue();

        // Verify new customer was created
        verify(customerRepository).findByTenantIdAndPhoneNumber(tenantId, "+9876543210");
        verify(customerRepository).save(any(Customer.class));

        // Check customer was added to store
        assertThat(customerStore.values())
                .anyMatch(c -> c.getPhoneNumber().equals("+9876543210")
                        && c.getName().equals("Jane Smith"));
    }

    @Test
    @DisplayName("CreateBooking: uses service duration from ServiceRepository")
    void testCreateBooking_UsesServiceDuration() {
        // Given: Service with 45-minute duration exists
        ServiceDefinition massage = createService(tenantId, "Massage", 45);
        serviceRepository.save(massage);

        // Mock booking service to capture the command
        when(mockBookingService.createBooking(any())).thenAnswer(inv -> {
            Appointment mockAppointment = mock(Appointment.class);
            when(mockAppointment.getId()).thenReturn(UUID.randomUUID());
            return Result.success(mockAppointment);
        });

        // Slots with massage service
        ConversationSlot slots = ConversationSlot.empty()
                .with(ConversationSlot.CUSTOMER_NAME, "Customer")
                .with(ConversationSlot.CUSTOMER_PHONE, "+1111111111")
                .with(ConversationSlot.SERVICE_TYPE, "Massage")
                .with(ConversationSlot.DATETIME_ISO, "2026-03-15T10:00:00");

        ActionContext context = new ActionContext(
                TenantId.of(tenantId),
                slots,
                List.of(),
                Map.of()
        );

        // When: Execute booking creation
        ActionResult<Appointment> result = createBookingAction.execute(context);

        // Then: Action succeeds
        assertThat(result.isSuccess()).isTrue();

        // Verify metadata includes service duration
        assertThat(result.getMetadata()).containsEntry("duration_minutes", 45);
    }

    @Test
    @DisplayName("CreateBooking: handles missing customer phone")
    void testCreateBooking_MissingPhone() {
        // Given: Slots without phone number
        ConversationSlot slots = ConversationSlot.empty()
                .with(ConversationSlot.CUSTOMER_NAME, "No Phone Customer")
                .with(ConversationSlot.SERVICE_TYPE, "Haircut")
                .with(ConversationSlot.DATETIME_ISO, "2026-03-15T14:00:00");

        ActionContext context = new ActionContext(
                TenantId.of(tenantId),
                slots,
                List.of(),
                Map.of()
        );

        // When: Execute booking creation
        ActionResult<Appointment> result = createBookingAction.execute(context);

        // Then: Action fails due to missing required slot
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getError()).isPresent();
    }

    // ==================== LookupFAQAction Tests ====================

    @Test
    @DisplayName("LookupFAQ: uses semantic search successfully")
    void testLookupFAQ_SemanticSearchSuccess() {
        // Given: Embedding service generates embedding
        float[] queryEmbedding = new float[]{0.1f, 0.2f, 0.3f};
        when(mockEmbeddingService.generateEmbedding(any(String.class)))
                .thenReturn(Result.success(Embedding.of(queryEmbedding)));

        // Knowledge search returns semantic results
        KnowledgeSearchResult searchResult = new KnowledgeSearchResult(
                createKnowledgeEntry("What are your hours?", "We're open 9 AM - 5 PM"),
                0.85 // High similarity score
        );
        when(mockKnowledgeSearchService.semanticSearch(any(UUID.class), any(Embedding.class), eq(5)))
                .thenReturn(List.of(searchResult));

        // Slots with user query
        ConversationSlot slots = ConversationSlot.empty()
                .with(ConversationSlot.USER_QUERY, "When are you open?");

        ActionContext context = new ActionContext(
                TenantId.of(tenantId),
                slots,
                List.of(),
                Map.of()
        );

        // When: Execute FAQ lookup
        ActionResult<String> result = lookupFAQAction.execute(context);

        // Then: Action succeeds with semantic search result
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).contains("We're open 9 AM - 5 PM");

        // Verify metadata
        assertThat(result.getMetadata())
                .containsEntry("searchMethod", "semantic")
                .containsKey("similarityScore");

        // Verify semantic search was used
        verify(mockEmbeddingService).generateEmbedding("When are you open?");
        verify(mockKnowledgeSearchService).semanticSearch(eq(tenantId), any(Embedding.class), eq(5));
    }

    @Test
    @DisplayName("LookupFAQ: falls back to text search when embedding fails")
    void testLookupFAQ_FallbackToTextSearch() {
        // Given: Embedding service fails
        when(mockEmbeddingService.generateEmbedding(any(String.class)))
                .thenReturn(Result.failure("OpenAI API unavailable"));

        // Text search returns results
        KnowledgeEntry textResult = createKnowledgeEntry(
                "What is your address?",
                "123 Main Street"
        );
        when(mockKnowledgeSearchService.textSearch(any(UUID.class), any(String.class), eq(5)))
                .thenReturn(List.of(textResult));

        // Slots with user query
        ConversationSlot slots = ConversationSlot.empty()
                .with(ConversationSlot.USER_QUERY, "Where are you located?");

        ActionContext context = new ActionContext(
                TenantId.of(tenantId),
                slots,
                List.of(),
                Map.of()
        );

        // When: Execute FAQ lookup
        ActionResult<String> result = lookupFAQAction.execute(context);

        // Then: Action succeeds with text search result
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).contains("123 Main Street");

        // Verify metadata shows text search was used
        assertThat(result.getMetadata())
                .containsEntry("searchMethod", "text");

        // Verify fallback path
        verify(mockEmbeddingService).generateEmbedding("Where are you located?");
        verify(mockKnowledgeSearchService).textSearch(tenantId, "Where are you located?", 5);
    }

    @Test
    @DisplayName("LookupFAQ: falls back to text search when no semantic results")
    void testLookupFAQ_FallbackWhenNoSemanticResults() {
        // Given: Embedding generation succeeds
        when(mockEmbeddingService.generateEmbedding(any(String.class)))
                .thenReturn(Result.success(Embedding.of(new float[]{0.1f, 0.2f})));

        // Semantic search returns empty list (no results above threshold)
        when(mockKnowledgeSearchService.semanticSearch(any(UUID.class), any(Embedding.class), eq(5)))
                .thenReturn(List.of());

        // Text search returns result
        KnowledgeEntry textResult = createKnowledgeEntry(
                "Rare question",
                "Rare answer"
        );
        when(mockKnowledgeSearchService.textSearch(any(UUID.class), any(String.class), eq(5)))
                .thenReturn(List.of(textResult));

        ConversationSlot slots = ConversationSlot.empty()
                .with(ConversationSlot.USER_QUERY, "Unusual query");

        ActionContext context = new ActionContext(
                TenantId.of(tenantId),
                slots,
                List.of(),
                Map.of()
        );

        // When: Execute FAQ lookup
        ActionResult<String> result = lookupFAQAction.execute(context);

        // Then: Falls back to text search
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).contains("Rare answer");
        assertThat(result.getMetadata()).containsEntry("searchMethod", "text");

        // Verify both methods were tried
        verify(mockKnowledgeSearchService).semanticSearch(any(), any(), eq(5));
        verify(mockKnowledgeSearchService).textSearch(any(), any(), eq(5));
    }

    @Test
    @DisplayName("LookupFAQ: handles no results found")
    void testLookupFAQ_NoResults() {
        // Given: Both semantic and text search return empty
        when(mockEmbeddingService.generateEmbedding(any()))
                .thenReturn(Result.success(Embedding.of(new float[]{0.1f})));
        when(mockKnowledgeSearchService.semanticSearch(any(), any(), eq(5)))
                .thenReturn(List.of());
        when(mockKnowledgeSearchService.textSearch(any(), any(), eq(5)))
                .thenReturn(List.of());

        ConversationSlot slots = ConversationSlot.empty()
                .with(ConversationSlot.USER_QUERY, "Completely unknown question");

        ActionContext context = new ActionContext(
                TenantId.of(tenantId),
                slots,
                List.of(),
                Map.of()
        );

        // When: Execute FAQ lookup
        ActionResult<String> result = lookupFAQAction.execute(context);

        // Then: Action fails with no results
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getError()).contains("No relevant knowledge found");
    }

    // ==================== Helper Methods ====================

    private ServiceDefinition createService(UUID tenantId, String name, int durationMinutes) {
        ServiceDefinition service = ServiceDefinition.create(
                tenantId,
                name,
                "Description for " + name,
                durationMinutes
        );
        return service;
    }

    private KnowledgeEntry createKnowledgeEntry(String question, String answer) {
        return KnowledgeEntry.create(
                tenantId,
                question,
                answer,
                com.worksphere.secretary.knowledge.domain.KnowledgeCategory.FAQ
        );
    }
}
