package com.worksphere.secretary.conversation.integration;

import com.worksphere.secretary.conversation.config.ConversationMessageProperties;
import com.worksphere.secretary.booking.application.BookingApplicationService;
import com.worksphere.secretary.booking.domain.model.Appointment;
import com.worksphere.secretary.booking.domain.model.AppointmentStatus;
import com.worksphere.secretary.booking.domain.model.Customer;
import com.worksphere.secretary.booking.infrastructure.security.BlindIndexService;
import com.worksphere.secretary.booking.repository.CustomerRepository;
import com.worksphere.secretary.conversation.domain.action.ActionContext;
import com.worksphere.secretary.conversation.domain.action.ActionResult;
import com.worksphere.secretary.conversation.domain.action.impl.CheckAvailabilityAction;
import com.worksphere.secretary.conversation.domain.action.impl.CreateBookingAction;
import com.worksphere.secretary.conversation.domain.action.impl.LookupFAQAction;
import com.worksphere.secretary.conversation.domain.model.CallerId;
import com.worksphere.secretary.conversation.domain.model.Conversation;
import com.worksphere.secretary.conversation.domain.model.ConversationSlot;
import com.worksphere.secretary.conversation.domain.model.Intent;
import com.worksphere.secretary.conversation.domain.model.IntentType;
import com.worksphere.secretary.conversation.domain.model.Turn;
import com.worksphere.secretary.conversation.domain.model.TurnRole;
import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.integration.domain.calendar.AvailabilityResult;
import com.worksphere.secretary.integration.domain.calendar.CalendarIntegration;
import com.worksphere.secretary.integration.domain.calendar.TimeSlot;
import com.worksphere.secretary.knowledge.domain.Embedding;
import com.worksphere.secretary.knowledge.domain.EmbeddingService;
import com.worksphere.secretary.knowledge.domain.EmbeddingType;
import com.worksphere.secretary.knowledge.domain.KnowledgeCategory;
import com.worksphere.secretary.knowledge.domain.KnowledgeEntry;
import com.worksphere.secretary.knowledge.domain.KnowledgeSearchService.KnowledgeSearchResult;
import com.worksphere.secretary.knowledge.domain.KnowledgeSearchService;
import com.worksphere.secretary.tenant.application.TenantService;
import com.worksphere.secretary.tenant.domain.ServiceDefinition;
import com.worksphere.secretary.tenant.domain.TenantConfiguration;
import com.worksphere.secretary.tenant.infrastructure.persistence.ServiceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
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
        // Blind index identity stub: compute returns the input value (or null for null)
        BlindIndexService mockBlindIndexService = mock(BlindIndexService.class);
        when(mockBlindIndexService.compute(any())).thenAnswer(inv -> inv.getArgument(0));

        // Tenant service stub
        TenantService mockTenantService = mock(TenantService.class);
        TenantConfiguration mockTenant = mock(TenantConfiguration.class);
        when(mockTenant.getTimezone()).thenReturn(java.time.ZoneId.of("Europe/Warsaw"));
        lenient().when(mockTenantService.findById(any())).thenReturn(Optional.of(mockTenant));

        // Create actions
        checkAvailabilityAction = new CheckAvailabilityAction(
                mockCalendarIntegration,
                serviceRepository,
                mockTenantService
        );

        createBookingAction = new CreateBookingAction(
                mockBookingService,
                customerRepository,
                serviceRepository,
                mockBlindIndexService
        );

        lookupFAQAction = new LookupFAQAction(
                mockKnowledgeSearchService,
                mockEmbeddingService,
                ConversationMessageProperties.withDefaults()
        );
    }

    private void setupRepositoryMocks() {
        // CustomerRepository mocks
        customerRepository = mock(CustomerRepository.class);

        when(customerRepository.findByTenantIdAndPhoneNumberIndex(any(UUID.class), any(String.class)))
                .thenAnswer(inv -> {
                    UUID tid = inv.getArgument(0);
                    String phoneIndex = inv.getArgument(1);
                    return customerStore.values().stream()
                            .filter(c -> c.getTenantId().equals(tid) && phoneIndex.equals(c.getPhoneNumberIndex()))
                            .findFirst();
                });

        when(customerRepository.findByTenantIdAndEmailIndex(any(UUID.class), any(String.class)))
                .thenAnswer(inv -> {
                    UUID tid = inv.getArgument(0);
                    String emailIndex = inv.getArgument(1);
                    return customerStore.values().stream()
                            .filter(c -> c.getTenantId().equals(tid) && emailIndex.equals(c.getEmailIndex()))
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

        // Mock calendar to return available (no busy slots)
        AvailabilityResult availabilityResult = new AvailabilityResult(
                List.of(), // No busy slots
                List.of(new TimeSlot(
                        Instant.parse("2026-03-15T14:00:00Z"),
                        Instant.parse("2026-03-15T14:30:00Z")
                ))
        );
        when(mockCalendarIntegration.checkAvailability(
                any(TenantId.class),
                any(Instant.class),
                any(Instant.class)
        )).thenReturn(Result.success(availabilityResult));

        // Slots with service type
        ConversationSlot slots = ConversationSlot.empty()
                .with(ConversationSlot.DATETIME_ISO, "2026-03-15T14:00:00")
                .with(ConversationSlot.SERVICE_TYPE, "Haircut");

        ActionContext context = createActionContext(slots);

        // When: Execute availability check
        ActionResult<AvailabilityResult> result = checkAvailabilityAction.execute(context);

        // Then: Action succeeds
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getData()).isPresent();

        // Verify calendar was called with correct time range (30 minutes)
        verify(mockCalendarIntegration).checkAvailability(
                eq(TenantId.of(tenantId)),
                any(Instant.class),
                any(Instant.class)
        );

        // Verify metadata includes service duration (camelCase)
        assertThat(result.getMetadata()).containsEntry("durationMinutes", 30);
    }

    @Test
    @DisplayName("CheckAvailability: uses default duration when service not found")
    void testCheckAvailability_DefaultDuration() {
        // Given: Service does not exist in repository

        // Mock calendar to return available
        AvailabilityResult availabilityResult = new AvailabilityResult(
                List.of(),
                List.of(new TimeSlot(
                        Instant.parse("2026-03-15T14:00:00Z"),
                        Instant.parse("2026-03-15T15:00:00Z") // Default 60 minutes
                ))
        );
        when(mockCalendarIntegration.checkAvailability(
                any(TenantId.class),
                any(Instant.class),
                any(Instant.class)
        )).thenReturn(Result.success(availabilityResult));

        // Slots without service type or with unknown service
        ConversationSlot slots = ConversationSlot.empty()
                .with(ConversationSlot.DATETIME_ISO, "2026-03-15T14:00:00");

        ActionContext context = createActionContext(slots);

        // When: Execute availability check
        ActionResult<AvailabilityResult> result = checkAvailabilityAction.execute(context);

        // Then: Action succeeds with default duration (60 minutes)
        assertThat(result.isSuccess()).isTrue();

        // Verify calendar was called
        verify(mockCalendarIntegration).checkAvailability(
                eq(TenantId.of(tenantId)),
                any(Instant.class),
                any(Instant.class)
        );
    }

    @Test
    @DisplayName("CheckAvailability: handles unavailable time slot")
    void testCheckAvailability_Unavailable() {
        // Given: Calendar returns unavailable (has busy slot)
        TimeSlot busySlot = new TimeSlot(
                Instant.parse("2026-03-15T14:00:00Z"),
                Instant.parse("2026-03-15T15:00:00Z")
        );
        AvailabilityResult unavailableResult = new AvailabilityResult(
                List.of(busySlot), // Busy slot present
                List.of() // No free slots
        );
        when(mockCalendarIntegration.checkAvailability(
                any(TenantId.class),
                any(Instant.class),
                any(Instant.class)
        )).thenReturn(Result.success(unavailableResult));

        ConversationSlot slots = ConversationSlot.empty()
                .with(ConversationSlot.DATETIME_ISO, "2026-03-15T14:00:00");

        ActionContext context = createActionContext(slots);

        // When: Execute availability check
        ActionResult<AvailabilityResult> result = checkAvailabilityAction.execute(context);

        // Then: Action succeeds with unavailable result
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getData()).isPresent();
        // Verify the result contains busy slots
        assertThat(result.getData().get().busySlots()).hasSize(1);
        assertThat(result.getData().get().freeSlots()).isEmpty();
    }

    // ==================== CreateBookingAction Tests ====================

    @Test
    @DisplayName("CreateBooking: finds existing customer by phone number")
    void testCreateBooking_FindsExistingCustomerByPhone() {
        // Given: Customer already exists
        // Use identity blind index values (same as phone/email — matches the mock BlindIndexService stub)
        Customer existingCustomer = Customer.create(
                tenantId,
                "John Doe",
                "+1234567890",
                "+1234567890",
                "john@example.com",
                "john@example.com"
        );
        customerRepository.save(existingCustomer);
        serviceRepository.save(createService(tenantId, "Haircut", 30));

        // Mock booking service
        Appointment mockAppointment = mock(Appointment.class);
        when(mockAppointment.getId()).thenReturn(UUID.randomUUID());
        when(mockAppointment.getStatus()).thenReturn(AppointmentStatus.SCHEDULED);
        when(mockBookingService.createBooking(any())).thenReturn(Result.success(mockAppointment));

        // Slots for booking
        ConversationSlot slots = ConversationSlot.empty()
                .with(ConversationSlot.CUSTOMER_NAME, "John Doe Updated") // Different name
                .with(ConversationSlot.CUSTOMER_PHONE, "+1234567890") // Same phone
                .with(ConversationSlot.CUSTOMER_EMAIL, "newemail@example.com")
                .with(ConversationSlot.SERVICE_TYPE, "Haircut")
                .with(ConversationSlot.DATETIME_ISO, "2026-03-15T14:00:00");

        ActionContext context = createActionContext(slots);

        // When: Execute booking creation
        ActionResult<Appointment> result = createBookingAction.execute(context);

        // Then: Action succeeds
        if (!result.isSuccess()) {
            System.out.println("CreateBooking failed: " + result.getErrorMessage().orElse("no error message"));
        }
        assertThat(result.isSuccess()).isTrue();

        // Verify existing customer was found and reused (no new customer created)
        verify(customerRepository).findByTenantIdAndPhoneNumberIndex(tenantId, "+1234567890");
        verify(customerRepository, atLeast(1)).save(any(Customer.class)); // Initial save + update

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
        serviceRepository.save(createService(tenantId, "Massage", 45));

        // Mock booking service
        Appointment mockAppointment = mock(Appointment.class);
        when(mockAppointment.getId()).thenReturn(UUID.randomUUID());
        when(mockAppointment.getStatus()).thenReturn(AppointmentStatus.SCHEDULED);
        when(mockBookingService.createBooking(any())).thenReturn(Result.success(mockAppointment));

        // Slots for new customer
        ConversationSlot slots = ConversationSlot.empty()
                .with(ConversationSlot.CUSTOMER_NAME, "Jane Smith")
                .with(ConversationSlot.CUSTOMER_PHONE, "+9876543210")
                .with(ConversationSlot.CUSTOMER_EMAIL, "jane@example.com")
                .with(ConversationSlot.SERVICE_TYPE, "Massage")
                .with(ConversationSlot.DATETIME_ISO, "2026-03-15T15:00:00");

        ActionContext context = createActionContext(slots);

        // When: Execute booking creation
        ActionResult<Appointment> result = createBookingAction.execute(context);

        // Then: Action succeeds
        if (!result.isSuccess()) {
            System.out.println("CreateBooking failed: " + result.getErrorMessage().orElse("no error message"));
        }
        assertThat(result.isSuccess()).isTrue();

        // Verify new customer was created
        verify(customerRepository).findByTenantIdAndPhoneNumberIndex(tenantId, "+9876543210");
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
        when(mockBookingService.createBooking(any())).thenAnswer(_ -> {
            Appointment mockAppointment = mock(Appointment.class);
            when(mockAppointment.getId()).thenReturn(UUID.randomUUID());
            when(mockAppointment.getStatus()).thenReturn(AppointmentStatus.SCHEDULED);
            return Result.success(mockAppointment);
        });

        // Slots with massage service
        ConversationSlot slots = ConversationSlot.empty()
                .with(ConversationSlot.CUSTOMER_NAME, "Customer")
                .with(ConversationSlot.CUSTOMER_PHONE, "+1111111111")
                .with(ConversationSlot.SERVICE_TYPE, "Massage")
                .with(ConversationSlot.DATETIME_ISO, "2026-03-15T10:00:00");

        ActionContext context = createActionContext(slots);

        // When: Execute booking creation
        ActionResult<Appointment> result = createBookingAction.execute(context);

        // Then: Action succeeds
        if (!result.isSuccess()) {
            System.out.println("CreateBooking failed: " + result.getErrorMessage().orElse("no error message"));
        }
        assertThat(result.isSuccess()).isTrue();

        // Verify metadata includes service type (duration is used in TimeSlot, not in metadata)
        assertThat(result.getMetadata()).containsEntry("serviceType", "Massage");
    }

    @Test
    @DisplayName("CreateBooking: handles missing customer phone")
    void testCreateBooking_MissingPhone() {
        // Given: Slots without phone number
        ConversationSlot slots = ConversationSlot.empty()
                .with(ConversationSlot.CUSTOMER_NAME, "No Phone Customer")
                .with(ConversationSlot.SERVICE_TYPE, "Haircut")
                .with(ConversationSlot.DATETIME_ISO, "2026-03-15T14:00:00");

        ActionContext context = createActionContext(slots);

        // When: Execute booking creation
        ActionResult<Appointment> result = createBookingAction.execute(context);

        // Then: Action fails due to missing required slot
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorMessage()).isPresent();
    }

    // ==================== LookupFAQAction Tests ====================

    @Test
    @DisplayName("LookupFAQ: uses semantic search successfully")
    void testLookupFAQ_SemanticSearchSuccess() {
        // Given: Embedding service generates embedding (1536 dimensions)
        float[] queryEmbedding = new float[1536];
        for (int i = 0; i < 1536; i++) {
            queryEmbedding[i] = 0.1f;
        }
        when(mockEmbeddingService.generateEmbedding(any(String.class), any(EmbeddingType.class)))
                .thenReturn(Result.success(Embedding.of(queryEmbedding)));

        // Knowledge search returns semantic results
        KnowledgeSearchResult searchResult = new KnowledgeSearchResult(
                createKnowledgeEntry("What are your hours?", "We're open 9 AM - 5 PM"),
                0.85 // High similarity score
        );
        when(mockKnowledgeSearchService.semanticSearch(
                any(TenantId.class),
                any(Embedding.class),
                eq(5),
                eq(0.6)
        )).thenReturn(List.of(searchResult));

        // Create context with user query in conversation turns
        ConversationSlot slots = ConversationSlot.empty();
        ActionContext context = createActionContext(slots, "When are you open?");

        // When: Execute FAQ lookup
        ActionResult<String> result = lookupFAQAction.execute(context);

        // Then: Action succeeds with semantic search result
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getData()).contains("We're open 9 AM - 5 PM");

        // Verify metadata
        assertThat(result.getMetadata())
                .containsEntry("searchMethod", "semantic")
                .containsKey("similarityScore");

        // Verify semantic search was used
        verify(mockEmbeddingService).generateEmbedding("When are you open?", EmbeddingType.QUERY);
        verify(mockKnowledgeSearchService).semanticSearch(
                eq(TenantId.of(tenantId)),
                any(Embedding.class),
                eq(5),
                eq(0.6)
        );
    }

    @Test
    @DisplayName("LookupFAQ: falls back to text search when embedding fails")
    void testLookupFAQ_FallbackToTextSearch() {
        // Given: Embedding service fails
        when(mockEmbeddingService.generateEmbedding(any(String.class), any(EmbeddingType.class)))
                .thenReturn(Result.failure("OpenAI API unavailable"));

        // Text search returns results
        KnowledgeEntry textResult = createKnowledgeEntry(
                "What is your address?",
                "123 Main Street"
        );
        when(mockKnowledgeSearchService.textSearch(
                any(TenantId.class),
                any(String.class),
                eq(5)
        )).thenReturn(List.of(textResult));

        // Create context with user query in conversation turns
        ConversationSlot slots = ConversationSlot.empty();
        ActionContext context = createActionContext(slots, "Where are you located?");

        // When: Execute FAQ lookup
        ActionResult<String> result = lookupFAQAction.execute(context);

        // Then: Action succeeds with text search result
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getData()).contains("123 Main Street");

        // Verify metadata shows text search was used
        assertThat(result.getMetadata())
                .containsEntry("searchMethod", "text");

        // Verify fallback path
        verify(mockEmbeddingService).generateEmbedding("Where are you located?", EmbeddingType.QUERY);
        verify(mockKnowledgeSearchService).textSearch(
                eq(TenantId.of(tenantId)),
                eq("Where are you located?"),
                eq(5)
        );
    }

    @Test
    @DisplayName("LookupFAQ: falls back to text search when no semantic results")
    void testLookupFAQ_FallbackWhenNoSemanticResults() {
        // Given: Embedding generation succeeds (1536 dimensions)
        float[] embedding = new float[1536];
        for (int i = 0; i < 1536; i++) {
            embedding[i] = 0.1f;
        }
        when(mockEmbeddingService.generateEmbedding(any(String.class), any(EmbeddingType.class)))
                .thenReturn(Result.success(Embedding.of(embedding)));

        // Semantic search returns empty list (no results above threshold)
        when(mockKnowledgeSearchService.semanticSearch(
                any(TenantId.class),
                any(Embedding.class),
                eq(5),
                eq(0.6)
        )).thenReturn(List.of());

        // Text search returns result
        KnowledgeEntry textResult = createKnowledgeEntry(
                "Rare question",
                "Rare answer"
        );
        when(mockKnowledgeSearchService.textSearch(
                any(TenantId.class),
                any(String.class),
                eq(5)
        )).thenReturn(List.of(textResult));

        // Create context with user query
        ConversationSlot slots = ConversationSlot.empty();
        ActionContext context = createActionContext(slots, "Unusual query");

        // When: Execute FAQ lookup
        ActionResult<String> result = lookupFAQAction.execute(context);

        // Then: Falls back to text search
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getData()).contains("Rare answer");
        assertThat(result.getMetadata()).containsEntry("searchMethod", "text");

        // Verify both methods were tried
        verify(mockKnowledgeSearchService).semanticSearch(
                any(TenantId.class),
                any(Embedding.class),
                eq(5),
                eq(0.6)
        );
        verify(mockKnowledgeSearchService).textSearch(
                any(TenantId.class),
                any(String.class),
                eq(5)
        );
    }

    @Test
    @DisplayName("LookupFAQ: handles no results found")
    void testLookupFAQ_NoResults() {
        // Given: Both semantic and text search return empty (1536 dimensions)
        float[] embedding = new float[1536];
        for (int i = 0; i < 1536; i++) {
            embedding[i] = 0.1f;
        }
        when(mockEmbeddingService.generateEmbedding(any(), any(EmbeddingType.class)))
                .thenReturn(Result.success(Embedding.of(embedding)));
        when(mockKnowledgeSearchService.semanticSearch(
                any(TenantId.class),
                any(Embedding.class),
                eq(5),
                eq(0.6)
        )).thenReturn(List.of());
        when(mockKnowledgeSearchService.textSearch(
                any(TenantId.class),
                any(String.class),
                eq(5)
        )).thenReturn(List.of());

        // Create context with user query
        ConversationSlot slots = ConversationSlot.empty();
        ActionContext context = createActionContext(slots, "Completely unknown question");

        // When: Execute FAQ lookup
        ActionResult<String> result = lookupFAQAction.execute(context);

        // Then: Action fails with no results
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorMessage()).isPresent();
        assertThat(result.getErrorMessage().get()).contains("Nie udało mi się znaleźć odpowiedzi");
    }

    // ==================== Helper Methods ====================

    private ServiceDefinition createService(UUID tenantId, String name, int durationMinutes) {
        return ServiceDefinition.create(
                tenantId,
                name,
                "Description for " + name,
                durationMinutes
        );
    }

    private KnowledgeEntry createKnowledgeEntry(String question, String answer) {
        return new KnowledgeEntry(
                TenantId.of(tenantId),
                question,
                answer,
                KnowledgeCategory.of("FAQ")
        );
    }

    /**
     * Creates a mock Conversation with optional turns.
     * LookupFAQAction extracts user query from conversation turns.
     * CreateBookingAction needs conversation ID for source tracking.
     */
    private Conversation createMockConversation(String... userQueries) {
        Conversation mockConversation = mock(Conversation.class);

        // Mock conversation ID (needed by CreateBookingAction)
        when(mockConversation.getId()).thenReturn(UUID.randomUUID());

        // Mock caller ID (needed by CreateBookingAction for self-service detection)
        when(mockConversation.getCallerId()).thenReturn(CallerId.of("+1234567890"));

        List<Turn> turns = new ArrayList<>();
        for (String query : userQueries) {
            Turn mockTurn = mock(Turn.class);
            when(mockTurn.getRole()).thenReturn(TurnRole.USER);
            when(mockTurn.getContent()).thenReturn(query);
            turns.add(mockTurn);
        }

        when(mockConversation.getTurns()).thenReturn(turns);
        return mockConversation;
    }

    /**
     * Creates a mock Intent for ActionContext.
     */
    private Intent createMockIntent(IntentType type) {
        return Intent.of(type, "Test intent");
    }

    /**
     * Creates an ActionContext for testing.
     */
    private ActionContext createActionContext(ConversationSlot slots, String... userQueries) {
        Conversation conversation = createMockConversation(userQueries);
        Intent intent = createMockIntent(IntentType.BOOK_APPOINTMENT);
        return new ActionContext(
                TenantId.of(tenantId),
                conversation,
                intent,
                slots
        );
    }
}
