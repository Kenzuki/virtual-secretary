package com.worksphere.secretary.telephony.integration;

import com.worksphere.secretary.conversation.application.ConversationApplicationService;
import com.worksphere.secretary.conversation.application.dto.ConversationResponse;
import com.worksphere.secretary.conversation.domain.model.*;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.application.*;
import com.worksphere.secretary.telephony.domain.model.Call;
import org.springframework.context.ApplicationEventPublisher;
import com.worksphere.secretary.telephony.domain.model.MediaStreamSession;
import com.worksphere.secretary.telephony.repository.CallRepository;
import com.worksphere.secretary.telephony.repository.MediaStreamSessionRepository;
import com.worksphere.secretary.telephony.util.builders.CallSetupBuilder;
import com.worksphere.secretary.telephony.util.builders.ConversationResponseBuilder;
import com.worksphere.secretary.telephony.util.builders.ActionResultBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Scenario-Based End-to-End Integration Tests
 * <p>
 * Stage 10.2: Testing Scenarios - Complete Business Flows
 * <p>
 * Tests real-world user journeys from start to finish:
 * - Scenario 1: FAQ queries (semantic search, text search fallback, not found)
 * - Scenario 2: Complete booking flows (happy path, alternatives, no availability)
 * - Scenario 3: User-requested escalation flows
 * <p>
 * These tests validate that the system works correctly for realistic use cases,
 * not just individual components.
 */
@DisplayName("Scenario-Based E2E Test - Real-World User Journeys")
class ScenarioBasedE2ETest {

    private VoiceProcessingOrchestrator orchestrator;
    private ConversationApplicationService conversationService;
    private SpeechSynthesisService speechSynthesisService;
    private CallEscalationService callEscalationService;

    private UUID tenantId;
    private String streamSid;
    private Call testCall;
    private Conversation conversation;

    @BeforeEach
    void setUp() {
        // Initialize test data using CallSetupBuilder
        tenantId = UUID.randomUUID();
        streamSid = "MS-scenario-test-stream";

        CallSetupBuilder.CallSetup setup = CallSetupBuilder.inboundCall()
                .withTenant(tenantId)
                .withCallerId("+48123456789")
                .withStreamSid(streamSid)
                .build();

        testCall = setup.getCall();
        MediaStreamSession testSession = setup.getSession();
        conversation = setup.getConversation();

        // Mock dependencies
        CallRepository callRepository = mock(CallRepository.class);
        MediaStreamSessionRepository sessionRepository = mock(MediaStreamSessionRepository.class);
        conversationService = mock(ConversationApplicationService.class);
        speechSynthesisService = mock(SpeechSynthesisService.class);
        TwilioTTSFallbackService twilioTTSFallbackService = mock(TwilioTTSFallbackService.class);
        callEscalationService = mock(CallEscalationService.class);
        ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
        TwilioMarkTracker twilioMarkTracker = new TwilioMarkTracker();

        // Configure properties
        VoicePipelineProperties properties = new VoicePipelineProperties(
                0.6,
                2000L,
                "Przepraszam, nie dosłyszałem. Czy możesz powtórzyć?",
                "Przepraszam, wystąpił problem z przetwarzaniem. Proszę poczekać, łączę z konsultantem.",
                true,
                true,
                "Witam w wirtualnym sekretariacie. W czym mogę pomóc?",
                false,
                "Dziękuję za rozmowę. Do widzenia!",
                100L,
                3,
                true,
                true,
                300L,
                30L,
                15L,
                "Przepraszam za problemy techniczne. Czy chciałbyś porozmawiać z naszym konsultantem?",
                "Przepraszam, mamy poważne problemy techniczne. Łączę Cię z naszym konsultantem.",
                true,
                "Czy jesteś tam? Czy mogę jeszcze w czymś pomóc?",
                "Przepraszam, osiągnęliśmy maksymalny czas rozmowy. Czy mogę Cię połączyć z konsultantem?",
                "Nie otrzymuję odpowiedzi. Kończę połączenie. Dziękuję za kontakt.",
                1000,
                5,
                5000L,
                100
        );

        // Setup repository mocks
        when(callRepository.findById(testCall.getId())).thenReturn(Optional.of(testCall));
        when(callRepository.save(any(Call.class))).thenAnswer(inv -> inv.getArgument(0));
        when(sessionRepository.findByStreamSid(streamSid)).thenReturn(Optional.of(testSession));

        // Setup TTS mocks - succeed by default
        when(speechSynthesisService.speak(anyString(), anyString()))
                .thenReturn(Result.success(null));
        when(twilioTTSFallbackService.speak(anyString(), anyString()))
                .thenReturn(Result.success(null));
        when(twilioTTSFallbackService.isAvailable(anyString()))
                .thenReturn(true);

        // Setup conversation service
        when(conversationService.startConversation(tenantId, testCall.getCallerId()))
                .thenReturn(conversation);
        when(callEscalationService.executeEscalation(any(), any(), any()))
                .thenReturn(Result.success(null));

        // Create orchestrator
        StreamContextRegistry registry = new StreamContextRegistry();
        orchestrator = new VoiceProcessingOrchestrator(
                conversationService,
                speechSynthesisService,
                twilioTTSFallbackService,
                callRepository,
                sessionRepository,
                properties,
                callEscalationService,
                eventPublisher,
                twilioMarkTracker,
                registry
        );
    }

    // ===================================================================================
    // Scenario 1: FAQ Queries
    // ===================================================================================

    @Test
    @DisplayName("Scenario 1.1: FAQ lookup - business hours question answered successfully")
    void testFAQBusinessHours_Success() {
        // Initialize pipeline
        orchestrator.initializePipeline(streamSid, testCall.getId());
        orchestrator.sendInitialGreeting(streamSid, tenantId, conversation.getId());

        // User asks about business hours
        String userQuestion = "What are your opening hours?";

        // Mock conversation service response with FAQ answer
        // (conversation service internally handles semantic search, text search fallback, etc.)
        Map<String, String> metadata = ActionResultBuilder.faqResult()
                .withSearchMethod("semantic")
                .withSimilarityScore(0.85)
                .withCategory("BUSINESS_HOURS")
                .withQuestion("What are our business hours?")
                .build();

        ConversationResponse response = ConversationResponseBuilder.create()
                .withConversationId(conversation.getId())
                .withText("We are open Monday to Friday, 9 AM to 5 PM, and Saturdays 10 AM to 2 PM.")
                .forFAQ()
                .withMetadata(metadata)
                .build();

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId),
                eq(conversation.getId()),
                eq(userQuestion)
        )).thenReturn(Result.success(response));

        // Process utterance
        Result<ConversationResponse> result = orchestrator.processTranscript(
                streamSid,
                userQuestion,
                0.92
        );

        // Assertions
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isPresent();

        ConversationResponse actualResponse = result.getValue().get();
        assertThat(actualResponse.action()).isEqualTo(ConversationAction.PROVIDE_INFORMATION);
        assertThat(actualResponse.currentState()).isEqualTo(ConversationState.INFO_QUERY);
        assertThat(actualResponse.responseText()).contains("Monday to Friday");
        assertThat(actualResponse.accumulatedSlots())
                .containsEntry("searchMethod", "semantic")
                .containsEntry("similarityScore", "0.85")
                .containsEntry("category", "BUSINESS_HOURS");

        // Verify TTS was called with the answer
        verify(speechSynthesisService).speak(
                eq(streamSid),
                contains("Monday to Friday")
        );

        // Verify conversation service was called
        verify(conversationService).processUtteranceWithOrchestration(
                eq(tenantId),
                eq(conversation.getId()),
                eq(userQuestion)
        );

        // Verify no escalation occurred
        verify(callEscalationService, never()).executeEscalation(any(), any(), any());

        orchestrator.finalizePipeline(streamSid);
    }

    @Test
    @DisplayName("Scenario 1.2: FAQ lookup - online consultations question answered")
    void testFAQOnlineConsultations_Success() {
        // Initialize pipeline
        orchestrator.initializePipeline(streamSid, testCall.getId());
        orchestrator.sendInitialGreeting(streamSid, tenantId, conversation.getId());

        // User asks question about online consultations
        String userQuestion = "Do you offer online consultations?";

        // Mock conversation service response
        // (in real scenario, this might use text search fallback if semantic fails)
        Map<String, String> metadata = ActionResultBuilder.faqResult()
                .withSearchMethod("text") // Indicates text search was used (could be fallback)
                .withCategory("SERVICES")
                .withQuestion("Do we offer online consultations?")
                .build();

        ConversationResponse response = ConversationResponseBuilder.create()
                .withConversationId(conversation.getId())
                .withText("Yes, we offer online consultations via video call. Please book through our website.")
                .forFAQ()
                .withMetadata(metadata)
                .build();

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId),
                eq(conversation.getId()),
                eq(userQuestion)
        )).thenReturn(Result.success(response));

        // Process utterance
        Result<ConversationResponse> result = orchestrator.processTranscript(
                streamSid,
                userQuestion,
                0.88
        );

        // Assertions
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isPresent();

        ConversationResponse actualResponse = result.getValue().get();
        assertThat(actualResponse.action()).isEqualTo(ConversationAction.PROVIDE_INFORMATION);
        assertThat(actualResponse.responseText()).contains("online consultations");
        assertThat(actualResponse.accumulatedSlots())
                .containsEntry("searchMethod", "text")
                .containsEntry("category", "SERVICES");

        // Verify TTS was called
        verify(speechSynthesisService).speak(
                eq(streamSid),
                contains("online consultations")
        );

        // Verify no escalation
        verify(callEscalationService, never()).executeEscalation(any(), any(), any());

        orchestrator.finalizePipeline(streamSid);
    }

    @Test
    @DisplayName("Scenario 1.3: FAQ not found - offers escalation to user")
    void testFAQNotFound_OffersEscalation() {
        // Initialize pipeline
        orchestrator.initializePipeline(streamSid, testCall.getId());
        orchestrator.sendInitialGreeting(streamSid, tenantId, conversation.getId());

        // User asks question that cannot be answered
        String userQuestion = "Do you have parking spots available?";

        // Mock conversation service response - FAQ not found, offers escalation
        // (conversation service tried semantic + text search, both failed)
        ConversationResponse response = ConversationResponseBuilder.create()
                .withConversationId(conversation.getId())
                .withText("I couldn't find information about that. Would you like to speak with someone?")
                .forFAQ()
                .withMetadata("faq_not_found", "true")
                .build();

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId),
                eq(conversation.getId()),
                eq(userQuestion)
        )).thenReturn(Result.success(response));

        // Process utterance
        Result<ConversationResponse> result = orchestrator.processTranscript(
                streamSid,
                userQuestion,
                0.90
        );

        // Assertions
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isPresent();

        ConversationResponse actualResponse = result.getValue().get();
        assertThat(actualResponse.responseText()).contains("couldn't find information");
        assertThat(actualResponse.responseText()).contains("speak with someone");
        assertThat(actualResponse.accumulatedSlots()).containsEntry("faq_not_found", "true");

        // Verify TTS message suggests escalation
        verify(speechSynthesisService).speak(
                eq(streamSid),
                contains("speak with someone")
        );

        // Verify conversation service processed the question
        verify(conversationService).processUtteranceWithOrchestration(
                eq(tenantId),
                eq(conversation.getId()),
                eq(userQuestion)
        );

        // Verify escalation was NOT executed yet (just offered)
        verify(callEscalationService, never()).executeEscalation(any(), any(), any());

        orchestrator.finalizePipeline(streamSid);
    }

    // ===================================================================================
    // Scenario 2: Booking Flows
    // ===================================================================================

    @Test
    @DisplayName("Scenario 2.1: Complete booking flow - first requested slot available")
    void testCompleteBooking_FirstSlotAvailable() {
        // Initialize pipeline
        orchestrator.initializePipeline(streamSid, testCall.getId());
        orchestrator.sendInitialGreeting(streamSid, tenantId, conversation.getId());

        // Turn 1: User initiates booking
        String utterance1 = "I'd like to book a haircut";
        ConversationResponse response1 = ConversationResponseBuilder.create()
                .withConversationId(conversation.getId())
                .withText("Of course, I'd be happy to help you book a haircut. When would you like to come in?")
                .forBooking()
                .withSlot("service_type", "haircut")
                .withCompletionPercentage(0.33)
                .build();

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId), eq(conversation.getId()), eq(utterance1)
        )).thenReturn(Result.success(response1));

        Result<ConversationResponse> result1 = orchestrator.processTranscript(streamSid, utterance1, 0.92);
        assertThat(result1.isSuccess()).isTrue();
        assertThat(result1.getValue()).isPresent();
        assertThat(result1.getValue().get().currentState()).isEqualTo(ConversationState.SLOT_FILLING);
        assertThat(result1.getValue().get().accumulatedSlots()).containsEntry("service_type", "haircut");

        // Turn 2: User provides date/time
        String utterance2 = "Tomorrow at 2 PM";
        Map<String, String> availabilityMeta = ActionResultBuilder.availabilityCheck()
                .withAvailability(true)
                .withDateTime("2026-02-07T14:00:00")
                .build();

        ConversationResponse response2 = ConversationResponseBuilder.create()
                .withConversationId(conversation.getId())
                .withText("Great! Tomorrow at 2 PM is available. May I have your name and phone number?")
                .forBooking()
                .withSlot("service_type", "haircut")
                .withSlot("datetime_iso", "2026-02-07T14:00:00")
                .withMetadata(availabilityMeta)
                .withCompletionPercentage(0.66)
                .build();

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId), eq(conversation.getId()), eq(utterance2)
        )).thenReturn(Result.success(response2));

        Result<ConversationResponse> result2 = orchestrator.processTranscript(streamSid, utterance2, 0.88);
        assertThat(result2.isSuccess()).isTrue();
        assertThat(result2.getValue()).isPresent();
        assertThat(result2.getValue().get().accumulatedSlots())
                .containsEntry("datetime_iso", "2026-02-07T14:00:00")
                .containsEntry("availability", "available");

        // Turn 3: User provides customer information
        String utterance3 = "My name is Jan Kowalski, phone +48123456789";
        ConversationResponse response3 = ConversationResponseBuilder.create()
                .withConversationId(conversation.getId())
                .withText("Perfect! Let me confirm: Haircut tomorrow at 2 PM for Jan Kowalski. Is that correct?")
                .forConfirmation()
                .withSlot("service_type", "haircut")
                .withSlot("datetime_iso", "2026-02-07T14:00:00")
                .withSlot("customer_name", "Jan Kowalski")
                .withSlot("phone_number", "+48123456789")
                .withCompletionPercentage(1.0)
                .build();

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId), eq(conversation.getId()), eq(utterance3)
        )).thenReturn(Result.success(response3));

        Result<ConversationResponse> result3 = orchestrator.processTranscript(streamSid, utterance3, 0.95);
        assertThat(result3.isSuccess()).isTrue();
        assertThat(result3.getValue()).isPresent();
        assertThat(result3.getValue().get().currentState()).isEqualTo(ConversationState.CONFIRMATION);
        assertThat(result3.getValue().get().completionPercentage()).isEqualTo(1.0);

        // Turn 4: User confirms booking
        String utterance4 = "Yes, that's correct";
        Map<String, String> bookingMeta = ActionResultBuilder.bookingSuccess()
                .withAppointmentId("APPT-12345")
                .withDateTime("2026-02-07T14:00:00")
                .withServiceType("haircut")
                .withConfirmationSent(true)
                .build();

        ConversationResponse response4 = ConversationResponseBuilder.create()
                .withConversationId(conversation.getId())
                .withText("Excellent! Your haircut is booked for tomorrow at 2 PM. You'll receive a confirmation SMS shortly.")
                .withAction(ConversationAction.EXECUTE_BOOKING)
                .withState(ConversationState.CONFIRMATION)
                .withMetadata(bookingMeta)
                .build();

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId), eq(conversation.getId()), eq(utterance4)
        )).thenReturn(Result.success(response4));

        Result<ConversationResponse> result4 = orchestrator.processTranscript(streamSid, utterance4, 0.97);
        assertThat(result4.isSuccess()).isTrue();
        assertThat(result4.getValue()).isPresent();
        assertThat(result4.getValue().get().action()).isEqualTo(ConversationAction.EXECUTE_BOOKING);
        assertThat(result4.getValue().get().accumulatedSlots())
                .containsEntry("appointmentId", "APPT-12345")
                .containsEntry("booking_status", "confirmed");

        // Verify TTS was called for greeting + all 4 turns
        verify(speechSynthesisService, times(5)).speak(eq(streamSid), anyString());

        // Verify no escalation
        verify(callEscalationService, never()).executeEscalation(any(), any(), any());

        orchestrator.finalizePipeline(streamSid);
    }

    @Test
    @DisplayName("Scenario 2.2: Booking with alternative slot when first choice unavailable")
    void testBooking_AlternativeSlotSuggested() {
        // Initialize pipeline
        orchestrator.initializePipeline(streamSid, testCall.getId());
        orchestrator.sendInitialGreeting(streamSid, tenantId, conversation.getId());

        // Turn 1: User requests specific time
        String utterance1 = "I want to book for tomorrow at 10 AM";
        Map<String, String> unavailableMeta = ActionResultBuilder.availabilityCheck()
                .withAvailability(false)
                .withDateTime("2026-02-07T10:00:00")
                .withAlternatives("11:00", "14:00", "16:00")
                .build();

        ConversationResponse response1 = ConversationResponseBuilder.create()
                .withConversationId(conversation.getId())
                .withText("I'm sorry, tomorrow at 10 AM is not available. However, I have openings at 11 AM, 2 PM, or 4 PM. Would any of these work for you?")
                .forBooking()
                .withSlot("requested_datetime", "2026-02-07T10:00:00")
                .withMetadata(unavailableMeta)
                .build();

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId), eq(conversation.getId()), eq(utterance1)
        )).thenReturn(Result.success(response1));

        Result<ConversationResponse> result1 = orchestrator.processTranscript(streamSid, utterance1, 0.90);
        assertThat(result1.isSuccess()).isTrue();
        assertThat(result1.getValue()).isPresent();
        assertThat(result1.getValue().get().accumulatedSlots())
                .containsEntry("availability", "unavailable")
                .containsEntry("alternatives", "11:00,14:00,16:00");

        // Turn 2: User accepts alternative time
        String utterance2 = "Yes, 11 AM works for me";
        Map<String, String> availableMeta = ActionResultBuilder.availabilityCheck()
                .withAvailability(true)
                .withDateTime("2026-02-07T11:00:00")
                .build();

        ConversationResponse response2 = ConversationResponseBuilder.create()
                .withConversationId(conversation.getId())
                .withText("Perfect! I've reserved tomorrow at 11 AM for you. May I have your name and phone number?")
                .forBooking()
                .withSlot("datetime_iso", "2026-02-07T11:00:00")
                .withMetadata(availableMeta)
                .withCompletionPercentage(0.66)
                .build();

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId), eq(conversation.getId()), eq(utterance2)
        )).thenReturn(Result.success(response2));

        Result<ConversationResponse> result2 = orchestrator.processTranscript(streamSid, utterance2, 0.93);
        assertThat(result2.isSuccess()).isTrue();
        assertThat(result2.getValue()).isPresent();
        assertThat(result2.getValue().get().accumulatedSlots())
                .containsEntry("datetime_iso", "2026-02-07T11:00:00")
                .containsEntry("availability", "available");

        // Turn 3: User provides information and confirms
        String utterance3 = "Anna Nowak, +48987654321";
        Map<String, String> bookingMeta = ActionResultBuilder.bookingSuccess()
                .withAppointmentId("APPT-67890")
                .withDateTime("2026-02-07T11:00:00")
                .withConfirmationSent(true)
                .build();

        ConversationResponse response3 = ConversationResponseBuilder.create()
                .withConversationId(conversation.getId())
                .withText("Great! Your appointment is confirmed for tomorrow at 11 AM, Anna. You'll receive a confirmation SMS.")
                .withAction(ConversationAction.EXECUTE_BOOKING)
                .withState(ConversationState.CONFIRMATION)
                .withMetadata(bookingMeta)
                .build();

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId), eq(conversation.getId()), eq(utterance3)
        )).thenReturn(Result.success(response3));

        Result<ConversationResponse> result3 = orchestrator.processTranscript(streamSid, utterance3, 0.96);
        assertThat(result3.isSuccess()).isTrue();
        assertThat(result3.getValue()).isPresent();
        assertThat(result3.getValue().get().action()).isEqualTo(ConversationAction.EXECUTE_BOOKING);
        assertThat(result3.getValue().get().accumulatedSlots()).containsEntry("appointmentId", "APPT-67890");

        // Verify alternative was suggested and accepted
        verify(speechSynthesisService).speak(eq(streamSid), contains("11 AM, 2 PM, or 4 PM"));
        verify(speechSynthesisService).speak(eq(streamSid), contains("11 AM for you"));

        // Verify no escalation
        verify(callEscalationService, never()).executeEscalation(any(), any(), any());

        orchestrator.finalizePipeline(streamSid);
    }

    @Test
    @DisplayName("Scenario 2.3: Booking with no availability - offers escalation")
    void testBooking_NoAvailability_Escalation() {
        // Initialize pipeline
        orchestrator.initializePipeline(streamSid, testCall.getId());
        orchestrator.sendInitialGreeting(streamSid, tenantId, conversation.getId());

        // Turn 1: User requests appointment for busy day
        String utterance1 = "I need an appointment tomorrow";
        Map<String, String> noAvailabilityMeta = ActionResultBuilder.noAvailability()
                .with("checked_date", "2026-02-07")
                .with("reason", "fully_booked")
                .build();

        ConversationResponse response1 = ConversationResponseBuilder.create()
                .withConversationId(conversation.getId())
                .withText("I'm sorry, we don't have any availability tomorrow. We're fully booked. Would you like me to connect you with someone who can help find an alternative date?")
                .forBooking()
                .withMetadata(noAvailabilityMeta)
                .build();

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId), eq(conversation.getId()), eq(utterance1)
        )).thenReturn(Result.success(response1));

        Result<ConversationResponse> result1 = orchestrator.processTranscript(streamSid, utterance1, 0.89);
        assertThat(result1.isSuccess()).isTrue();
        assertThat(result1.getValue()).isPresent();
        assertThat(result1.getValue().get().accumulatedSlots())
                .containsEntry("availability", "unavailable")
                .containsEntry("reason", "fully_booked");
        assertThat(result1.getValue().get().responseText()).contains("connect you with someone");

        // Verify TTS suggests escalation
        verify(speechSynthesisService).speak(
                eq(streamSid),
                contains("connect you with someone")
        );

        // Verify no booking was created
        ConversationResponse actualResponse = result1.getValue().get();
        assertThat(actualResponse.action()).isNotEqualTo(ConversationAction.EXECUTE_BOOKING);

        // Verify escalation was NOT executed yet (just offered)
        verify(callEscalationService, never()).executeEscalation(any(), any(), any());

        orchestrator.finalizePipeline(streamSid);
    }

    @Test
    @DisplayName("Scenario 2.4: Booking for existing customer - customer info pre-filled")
    void testBooking_ExistingCustomer() {
        // Initialize pipeline
        orchestrator.initializePipeline(streamSid, testCall.getId());
        orchestrator.sendInitialGreeting(streamSid, tenantId, conversation.getId());

        // Turn 1: User initiates booking
        String utterance1 = "I'd like to book a consultation";
        ConversationResponse response1 = ConversationResponseBuilder.create()
                .withConversationId(conversation.getId())
                .withText("I'd be happy to help you book a consultation. When would you like to come in?")
                .forBooking()
                .withSlot("service_type", "consultation")
                .build();

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId), eq(conversation.getId()), eq(utterance1)
        )).thenReturn(Result.success(response1));

        Result<ConversationResponse> result1 = orchestrator.processTranscript(streamSid, utterance1, 0.91);
        assertThat(result1.isSuccess()).isTrue();

        // Turn 2: User provides phone number of existing customer
        String utterance2 = "Tomorrow at 3 PM. My phone is +48123456789";
        Map<String, String> existingCustomerMeta = ActionResultBuilder.bookingSuccess()
                .withDateTime("2026-02-07T15:00:00")
                .withExistingCustomer(true)
                .withCustomerId("CUST-12345")
                .with("customer_name", "Jan Kowalski")
                .with("customer_phone", "+48123456789")
                .build();

        ConversationResponse response2 = ConversationResponseBuilder.create()
                .withConversationId(conversation.getId())
                .withText("Welcome back, Jan Kowalski! I found your previous booking information. Tomorrow at 3 PM is available. Shall I confirm your consultation?")
                .forConfirmation()
                .withSlot("service_type", "consultation")
                .withSlot("datetime_iso", "2026-02-07T15:00:00")
                .withSlot("phone_number", "+48123456789")
                .withMetadata(existingCustomerMeta)
                .build();

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId), eq(conversation.getId()), eq(utterance2)
        )).thenReturn(Result.success(response2));

        Result<ConversationResponse> result2 = orchestrator.processTranscript(streamSid, utterance2, 0.94);
        assertThat(result2.isSuccess()).isTrue();
        assertThat(result2.getValue()).isPresent();
        assertThat(result2.getValue().get().currentState()).isEqualTo(ConversationState.CONFIRMATION);
        assertThat(result2.getValue().get().accumulatedSlots())
                .containsEntry("existing_customer", "true")
                .containsEntry("customerId", "CUST-12345")
                .containsEntry("customer_name", "Jan Kowalski");

        // Turn 3: User confirms
        String utterance3 = "Yes, please";
        Map<String, String> confirmedBookingMeta = ActionResultBuilder.bookingSuccess()
                .withAppointmentId("APPT-54321")
                .withDateTime("2026-02-07T15:00:00")
                .withServiceType("consultation")
                .withCustomerId("CUST-12345")
                .withConfirmationSent(true)
                .build();

        ConversationResponse response3 = ConversationResponseBuilder.create()
                .withConversationId(conversation.getId())
                .withText("Perfect! Your consultation is confirmed for tomorrow at 3 PM. See you then, Jan!")
                .withAction(ConversationAction.EXECUTE_BOOKING)
                .withState(ConversationState.CONFIRMATION)
                .withMetadata(confirmedBookingMeta)
                .build();

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId), eq(conversation.getId()), eq(utterance3)
        )).thenReturn(Result.success(response3));

        Result<ConversationResponse> result3 = orchestrator.processTranscript(streamSid, utterance3, 0.98);
        assertThat(result3.isSuccess()).isTrue();
        assertThat(result3.getValue()).isPresent();
        assertThat(result3.getValue().get().action()).isEqualTo(ConversationAction.EXECUTE_BOOKING);
        assertThat(result3.getValue().get().accumulatedSlots()).containsEntry("appointmentId", "APPT-54321");

        // Verify customer was recognized
        verify(speechSynthesisService).speak(eq(streamSid), contains("Welcome back, Jan Kowalski"));

        // Verify no escalation
        verify(callEscalationService, never()).executeEscalation(any(), any(), any());

        orchestrator.finalizePipeline(streamSid);
    }

    // ===================================================================================
    // Scenario 3: Escalation Flows
    // ===================================================================================

    @Test
    @DisplayName("Scenario 3.1: User explicitly requests escalation")
    void testUserRequestsEscalation_Explicit() {
        // Initialize pipeline
        orchestrator.initializePipeline(streamSid, testCall.getId());
        orchestrator.sendInitialGreeting(streamSid, tenantId, conversation.getId());

        // Turn 1: User directly asks to speak with someone
        String utterance1 = "Can I speak with a person?";
        ConversationResponse response1 = ConversationResponseBuilder.create()
                .withConversationId(conversation.getId())
                .withText("Of course! I'll connect you with someone right away.")
                .forEscalation()
                .withMetadata("escalation_reason", "user_requested")
                .withMetadata("escalation_type", "explicit")
                .build();

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId), eq(conversation.getId()), eq(utterance1)
        )).thenReturn(Result.success(response1));

        // Process utterance
        Result<ConversationResponse> result = orchestrator.processTranscript(streamSid, utterance1, 0.94);
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isPresent();

        ConversationResponse actualResponse = result.getValue().get();
        assertThat(actualResponse.action()).isEqualTo(ConversationAction.ESCALATE);
        assertThat(actualResponse.currentState()).isEqualTo(ConversationState.ESCALATION);
        assertThat(actualResponse.accumulatedSlots())
                .containsEntry("escalation_reason", "user_requested")
                .containsEntry("escalation_type", "explicit");

        // Verify TTS informed user of escalation
        verify(speechSynthesisService).speak(
                eq(streamSid),
                contains("connect you")
        );

        // Verify escalation was executed
        verify(callEscalationService).executeEscalation(
                eq(testCall.getId()),
                eq(tenantId),
                argThat(context -> "user_requested".equals(context.get("escalation_reason")))
        );

        orchestrator.finalizePipeline(streamSid);
    }

    @Test
    @DisplayName("Scenario 3.2: Escalation after FAQ not found and user accepts")
    void testEscalation_AfterFAQNotFound() {
        // Initialize pipeline
        orchestrator.initializePipeline(streamSid, testCall.getId());
        orchestrator.sendInitialGreeting(streamSid, tenantId, conversation.getId());

        // Turn 1: User asks question that can't be answered
        String utterance1 = "Do you accept cryptocurrency payments?";
        ConversationResponse response1 = ConversationResponseBuilder.create()
                .withConversationId(conversation.getId())
                .withText("I'm sorry, I don't have information about that. Would you like me to connect you with someone who can help?")
                .forFAQ()
                .withMetadata("faq_not_found", "true")
                .withMetadata("suggested_action", "escalation")
                .build();

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId), eq(conversation.getId()), eq(utterance1)
        )).thenReturn(Result.success(response1));

        Result<ConversationResponse> result1 = orchestrator.processTranscript(streamSid, utterance1, 0.91);
        assertThat(result1.isSuccess()).isTrue();
        assertThat(result1.getValue()).isPresent();
        assertThat(result1.getValue().get().accumulatedSlots())
                .containsEntry("faq_not_found", "true")
                .containsEntry("suggested_action", "escalation");

        // Verify escalation was offered (not executed yet)
        verify(speechSynthesisService).speak(
                eq(streamSid),
                contains("connect you with someone")
        );
        verify(callEscalationService, never()).executeEscalation(any(), any(), any());

        // Turn 2: User accepts escalation offer
        String utterance2 = "Yes, please";
        ConversationResponse response2 = ConversationResponseBuilder.create()
                .withConversationId(conversation.getId())
                .withText("Great! I'm connecting you now. Please hold.")
                .forEscalation()
                .withMetadata("escalation_reason", "faq_not_found")
                .withMetadata("escalation_type", "offered_and_accepted")
                .withMetadata("original_question", "Do you accept cryptocurrency payments?")
                .build();

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId), eq(conversation.getId()), eq(utterance2)
        )).thenReturn(Result.success(response2));

        Result<ConversationResponse> result2 = orchestrator.processTranscript(streamSid, utterance2, 0.96);
        assertThat(result2.isSuccess()).isTrue();
        assertThat(result2.getValue()).isPresent();
        assertThat(result2.getValue().get().action()).isEqualTo(ConversationAction.ESCALATE);
        assertThat(result2.getValue().get().currentState()).isEqualTo(ConversationState.ESCALATION);

        // Verify escalation was executed after user acceptance
        verify(callEscalationService).executeEscalation(
                eq(testCall.getId()),
                eq(tenantId),
                argThat(context ->
                        "faq_not_found".equals(context.get("escalation_reason")) &&
                        "Do you accept cryptocurrency payments?".equals(context.get("original_question"))
                )
        );

        // Verify TTS informed user
        verify(speechSynthesisService).speak(
                eq(streamSid),
                contains("connecting you now")
        );

        orchestrator.finalizePipeline(streamSid);
    }
}
