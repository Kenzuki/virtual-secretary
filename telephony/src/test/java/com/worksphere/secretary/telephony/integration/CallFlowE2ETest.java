package com.worksphere.secretary.telephony.integration;

import com.worksphere.secretary.conversation.application.ConversationApplicationService;
import com.worksphere.secretary.conversation.application.dto.ConversationResponse;
import com.worksphere.secretary.conversation.domain.model.*;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.application.*;
import com.worksphere.secretary.telephony.domain.model.Call;
import org.springframework.context.ApplicationEventPublisher;
import com.worksphere.secretary.telephony.domain.model.CallDirection;
import com.worksphere.secretary.telephony.domain.model.MediaStreamSession;
import com.worksphere.secretary.telephony.domain.model.TwilioCallSid;
import com.worksphere.secretary.telephony.repository.CallRepository;
import com.worksphere.secretary.telephony.repository.MediaStreamSessionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Comprehensive End-to-End Integration Tests for complete call flows.
 * <p>
 * Stage 10.1 - Phase 6: Complete E2E Testing
 * <p>
 * These tests simulate real-world conversation scenarios from start to finish,
 * validating the integration of all system components:
 * - Speech-to-Text (STT) simulation
 * - Conversation orchestration (LLM)
 * - Text-to-Speech (TTS)
 * - Action execution
 * - Error recovery
 * - Timeout handling
 * - Escalation flows
 * <p>
 * Unlike unit/integration tests that focus on specific components,
 * E2E tests validate complete user journeys.
 */
@DisplayName("End-to-End Call Flow Test")
class CallFlowE2ETest {

    private VoiceProcessingOrchestrator orchestrator;
    private ConversationApplicationService conversationService;
    private SpeechSynthesisService speechSynthesisService;
    private TwilioTTSFallbackService twilioTTSFallbackService;
    private CallRepository callRepository;
    private MediaStreamSessionRepository sessionRepository;
    private VoicePipelineProperties properties;
    private CallEscalationService callEscalationService;
    private ApplicationEventPublisher eventPublisher;
    private TwilioMarkTracker twilioMarkTracker;

    private UUID tenantId;
    private String streamSid;
    private Call testCall;
    private Conversation conversation;

    @BeforeEach
    void setUp() {
        // Initialize test data
        tenantId = UUID.randomUUID();
        streamSid = "MS-e2e-test-stream";

        // Create test call
        testCall = Call.initiate(
                tenantId,
                TwilioCallSid.of("CA12345678901234567890123456789012"),
                CallerId.of("+48123456789"),
                null,
                CallDirection.INBOUND
        );
        testCall.answer();

        // Create conversation
        conversation = Conversation.start(tenantId, testCall.getCallerId());

        // Create test session
        MediaStreamSession testSession = MediaStreamSession.start(testCall.getId(), streamSid, "CA12345678901234567890123456789012");

        // Mock dependencies
        callRepository = mock(CallRepository.class);
        sessionRepository = mock(MediaStreamSessionRepository.class);
        conversationService = mock(ConversationApplicationService.class);
        speechSynthesisService = mock(SpeechSynthesisService.class);
        twilioTTSFallbackService = mock(TwilioTTSFallbackService.class);
        callEscalationService = mock(CallEscalationService.class);
        eventPublisher = mock(ApplicationEventPublisher.class);
        twilioMarkTracker = new TwilioMarkTracker();

        // Configure properties
        properties = new VoicePipelineProperties(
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

        // Setup TTS mocks - always succeed by default
        when(speechSynthesisService.speak(anyString(), anyString()))
                .thenReturn(Result.success(null));
        when(twilioTTSFallbackService.speak(anyString(), anyString()))
                .thenReturn(Result.success(null));
        when(twilioTTSFallbackService.isAvailable(anyString()))
                .thenReturn(true);

        // Setup conversation service - start conversation
        when(conversationService.startConversation(tenantId, testCall.getCallerId()))
                .thenReturn(conversation);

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

    @Test
    @DisplayName("E2E: Complete appointment booking flow with multiple turns")
    void testCompleteAppointmentBookingFlow() {
        // Stage 1: Pipeline Initialization
        Result<Conversation> initResult = orchestrator.initializePipeline(streamSid, testCall.getId());
        assertThat(initResult.isSuccess()).isTrue();
        assertThat(initResult.getValue()).isPresent();

        // Stage 2: Initial Greeting
        Result<Void> greetingResult = orchestrator.sendInitialGreeting(
                streamSid,
                tenantId,
                conversation.getId()
        );
        assertThat(greetingResult.isSuccess()).isTrue();
        verify(speechSynthesisService).speak(
                eq(streamSid),
                eq(properties.defaultGreetingMessage())
        );

        // Stage 3: User initiates appointment booking
        String utterance1 = "Dzień dobry, chciałbym umówić wizytę";
        ConversationResponse response1 = ConversationResponse.of(
                conversation.getId(),
                "Oczywiście, chętnie umówię wizytę. Na kiedy Pan myśli?",
                ConversationAction.CONTINUE_SLOT_FILLING,
                ConversationState.SLOT_FILLING,
                false,
                Map.of("booking_state", "awaiting_date"),
                0.0
        );

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId),
                eq(conversation.getId()),
                eq(utterance1)
        )).thenReturn(Result.success(response1));

        Result<ConversationResponse> result1 = orchestrator.processTranscript(
                streamSid,
                utterance1,
                0.92
        );

        assertThat(result1.isSuccess()).isTrue();
        assertThat(result1.getValue()).isPresent();
        assertThat(result1.getValue().get().currentState()).isEqualTo(ConversationState.SLOT_FILLING);
        verify(speechSynthesisService).speak(
                eq(streamSid),
                contains("Na kiedy Pan myśli")
        );

        // Stage 4: User provides date
        String utterance2 = "Może jutro o 10 rano?";
        ConversationResponse response2 = ConversationResponse.of(
                conversation.getId(),
                "Sprawdzam dostępność na jutro o 10:00... Niestety, ten termin jest zajęty. Czy 11:00 byłoby dla Pana odpowiednie?",
                ConversationAction.CONTINUE_SLOT_FILLING,
                ConversationState.SLOT_FILLING,
                false,
                Map.of("booking_state", "proposing_alternative", "proposed_time", "11:00"),
                0.0
        );

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId),
                eq(conversation.getId()),
                eq(utterance2)
        )).thenReturn(Result.success(response2));

        Result<ConversationResponse> result2 = orchestrator.processTranscript(
                streamSid,
                utterance2,
                0.88
        );

        assertThat(result2.isSuccess()).isTrue();
        assertThat(result2.getValue()).isPresent();
        verify(speechSynthesisService).speak(
                eq(streamSid),
                contains("11:00")
        );

        // Stage 5: User accepts alternative time
        String utterance3 = "Tak, 11 będzie w porządku";
        ConversationResponse response3 = ConversationResponse.of(
                conversation.getId(),
                "Doskonale! Zarezerwowałem wizytę na jutro o 11:00. Czy potrzebuje Pan jeszcze czegoś?",
                ConversationAction.EXECUTE_BOOKING,
                ConversationState.CONFIRMATION,
                false,
                Map.of("booking_state", "confirmed", "appointment_time", "11:00"),
                0.0
        );

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId),
                eq(conversation.getId()),
                eq(utterance3)
        )).thenReturn(Result.success(response3));

        Result<ConversationResponse> result3 = orchestrator.processTranscript(
                streamSid,
                utterance3,
                0.95
        );

        assertThat(result3.isSuccess()).isTrue();
        assertThat(result3.getValue()).isPresent();
        assertThat(result3.getValue().get().action()).isEqualTo(ConversationAction.EXECUTE_BOOKING);
        assertThat(result3.getValue().get().currentState()).isEqualTo(ConversationState.CONFIRMATION);

        // Stage 6: User ends conversation
        String utterance4 = "To wszystko, dziękuję. Do widzenia";
        ConversationResponse response4 = ConversationResponse.of(
                conversation.getId(),
                "Dziękuję za rozmowę. Do widzenia!",
                ConversationAction.END_CONVERSATION,
                ConversationState.GOODBYE,
                false,
                new HashMap<>(),
                0.0
        );

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId),
                eq(conversation.getId()),
                eq(utterance4)
        )).thenReturn(Result.success(response4));

        Result<ConversationResponse> result4 = orchestrator.processTranscript(
                streamSid,
                utterance4,
                0.97
        );

        assertThat(result4.isSuccess()).isTrue();
        assertThat(result4.getValue()).isPresent();
        assertThat(result4.getValue().get().currentState()).isEqualTo(ConversationState.GOODBYE);
        verify(speechSynthesisService).speak(
                eq(streamSid),
                eq("Dziękuję za rozmowę. Do widzenia!")
        );

        // Stage 7: Pipeline finalization
        orchestrator.finalizePipeline(streamSid);
        assertThat(orchestrator.getConversationId(streamSid)).isEmpty();

        // Verify no escalations occurred during successful flow
        verify(callEscalationService, never()).executeEscalation(any(), any(), any());
    }

    @Test
    @DisplayName("E2E: Information query with error recovery and continuation")
    void testInformationQueryWithErrorRecovery() {
        // Initialize
        orchestrator.initializePipeline(streamSid, testCall.getId());
        orchestrator.sendInitialGreeting(streamSid, tenantId, conversation.getId());

        // Stage 1: User asks about hours
        String utterance1 = "What are your opening hours?";
        ConversationResponse response1 = ConversationResponse.of(
                conversation.getId(),
                "We are open Monday to Friday, 9 AM to 5 PM, and Saturdays from 10 AM to 2 PM.",
                ConversationAction.PROVIDE_INFORMATION,
                ConversationState.INFO_QUERY,
                false,
                new HashMap<>(),
                0.0
        );

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId),
                eq(conversation.getId()),
                eq(utterance1)
        )).thenReturn(Result.success(response1));

        Result<ConversationResponse> result1 = orchestrator.processTranscript(
                streamSid,
                utterance1,
                0.90
        );

        assertThat(result1.isSuccess()).isTrue();
        verify(speechSynthesisService).speak(
                eq(streamSid),
                contains("Monday to Friday")
        );

        // Stage 2: TTS fails once (simulating temporary glitch)
        reset(speechSynthesisService);
        when(speechSynthesisService.speak(anyString(), anyString()))
                .thenReturn(Result.failure("TTS service temporarily unavailable"));

        String utterance2 = "And what's your address?";
        ConversationResponse response2 = ConversationResponse.of(
                conversation.getId(),
                "Our address is 123 Main Street, Warsaw.",
                ConversationAction.PROVIDE_INFORMATION,
                ConversationState.INFO_QUERY,
                false,
                new HashMap<>(),
                0.0
        );

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId),
                eq(conversation.getId()),
                eq(utterance2)
        )).thenReturn(Result.success(response2));

        Result<ConversationResponse> result2 = orchestrator.processTranscript(
                streamSid,
                utterance2,
                0.87
        );

        // Despite TTS failure, conversation state should be updated
        assertThat(result2.isSuccess()).isTrue();
        assertThat(result2.getValue()).isPresent();

        // Stage 3: TTS recovers, conversation continues normally
        reset(speechSynthesisService);
        when(speechSynthesisService.speak(anyString(), anyString()))
                .thenReturn(Result.success(null));

        String utterance3 = "Thank you, goodbye";
        ConversationResponse response3 = ConversationResponse.of(
                conversation.getId(),
                "Dziękuję za rozmowę. Do widzenia!",
                ConversationAction.END_CONVERSATION,
                ConversationState.GOODBYE,
                false,
                new HashMap<>(),
                0.0
        );

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId),
                eq(conversation.getId()),
                eq(utterance3)
        )).thenReturn(Result.success(response3));

        Result<ConversationResponse> result3 = orchestrator.processTranscript(
                streamSid,
                utterance3,
                0.95
        );

        assertThat(result3.isSuccess()).isTrue();
        assertThat(result3.getValue()).isPresent();
        assertThat(result3.getValue().get().currentState()).isEqualTo(ConversationState.GOODBYE);

        // Verify error was recovered and no escalation occurred (only 1 error)
        verify(callEscalationService, never()).executeEscalation(any(), any(), any());

        orchestrator.finalizePipeline(streamSid);
    }

    @Test
    @DisplayName("E2E: Multi-turn conversation with low confidence recovery")
    void testMultiTurnWithLowConfidenceRecovery() {
        // Initialize
        orchestrator.initializePipeline(streamSid, testCall.getId());
        orchestrator.sendInitialGreeting(streamSid, tenantId, conversation.getId());

        // Stage 1: Clear utterance - user wants to cancel appointment
        String utterance1 = "I need to cancel my appointment";
        ConversationResponse response1 = ConversationResponse.of(
                conversation.getId(),
                "Oczywiście, pomogę w odwołaniu wizyty. Na kiedy była zaplanowana?",
                ConversationAction.CONTINUE_SLOT_FILLING,
                ConversationState.SLOT_FILLING,
                false,
                new HashMap<>(),
                0.0
        );

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId),
                eq(conversation.getId()),
                eq(utterance1)
        )).thenReturn(Result.success(response1));

        Result<ConversationResponse> result1 = orchestrator.processTranscript(
                streamSid,
                utterance1,
                0.92
        );

        assertThat(result1.isSuccess()).isTrue();
        assertThat(result1.getValue()).isPresent();
        assertThat(result1.getValue().get().currentState()).isEqualTo(ConversationState.SLOT_FILLING);

        // Stage 2: Low confidence utterance (background noise, unclear speech)
        Result<ConversationResponse> result2 = orchestrator.processTranscript(
                streamSid,
                "mumble... something... unclear",
                0.35 // Below threshold
        );

        assertThat(result2.isSuccess()).isTrue();
        assertThat(result2.getValue()).isPresent();
        ConversationResponse clarificationResponse = result2.getValue().get();
        assertThat(clarificationResponse.action()).isEqualTo(ConversationAction.REQUEST_CLARIFICATION);
        verify(speechSynthesisService).speak(
                eq(streamSid),
                contains("nie dosłyszałem")
        );

        // Stage 3: User repeats with high confidence
        String utterance3 = "It was scheduled for tomorrow at 2 PM";
        ConversationResponse response3 = ConversationResponse.of(
                conversation.getId(),
                "Znalazłem wizytę na jutro o 14:00. Czy chce Pan ją odwołać?",
                ConversationAction.PROCEED_TO_CONFIRMATION,
                ConversationState.SLOT_FILLING,
                false,
                Map.of("appointment_found", "true", "time", "14:00"),
                0.0
        );

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId),
                eq(conversation.getId()),
                eq(utterance3)
        )).thenReturn(Result.success(response3));

        Result<ConversationResponse> result3 = orchestrator.processTranscript(
                streamSid,
                utterance3,
                0.94
        );

        assertThat(result3.isSuccess()).isTrue();
        assertThat(result3.getValue()).isPresent();
        assertThat(result3.getValue().get().action()).isEqualTo(ConversationAction.PROCEED_TO_CONFIRMATION);

        // Stage 4: User confirms
        String utterance4 = "Yes, please cancel it";
        ConversationResponse response4 = ConversationResponse.of(
                conversation.getId(),
                "Wizyta została odwołana. Czy mogę jeszcze w czymś pomóc?",
                ConversationAction.EXECUTE_CANCEL,
                ConversationState.CONFIRMATION,
                false,
                Map.of("cancellation_confirmed", "true"),
                0.0
        );

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId),
                eq(conversation.getId()),
                eq(utterance4)
        )).thenReturn(Result.success(response4));

        Result<ConversationResponse> result4 = orchestrator.processTranscript(
                streamSid,
                utterance4,
                0.96
        );

        assertThat(result4.isSuccess()).isTrue();
        assertThat(result4.getValue()).isPresent();
        assertThat(result4.getValue().get().action()).isEqualTo(ConversationAction.EXECUTE_CANCEL);
        assertThat(result4.getValue().get().currentState()).isEqualTo(ConversationState.CONFIRMATION);

        // Stage 5: Goodbye
        String utterance5 = "No, that's all. Thank you";
        ConversationResponse response5 = ConversationResponse.of(
                conversation.getId(),
                "Dziękuję za rozmowę. Do widzenia!",
                ConversationAction.END_CONVERSATION,
                ConversationState.GOODBYE,
                false,
                new HashMap<>(),
                0.0
        );

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId),
                eq(conversation.getId()),
                eq(utterance5)
        )).thenReturn(Result.success(response5));

        Result<ConversationResponse> result5 = orchestrator.processTranscript(
                streamSid,
                utterance5,
                0.93
        );

        assertThat(result5.isSuccess()).isTrue();
        assertThat(result5.getValue()).isPresent();
        assertThat(result5.getValue().get().currentState()).isEqualTo(ConversationState.GOODBYE);

        orchestrator.finalizePipeline(streamSid);

        // Verify low confidence triggered clarification but not escalation
        verify(callEscalationService, never()).executeEscalation(any(), any(), any());
    }

    @Test
    @DisplayName("E2E: Conversation with silence timeout triggers prompt then recovery")
    void testConversationWithSilenceRecovery() throws InterruptedException {
        // Configure shorter timeouts for testing
        VoicePipelineProperties shortTimeouts = new VoicePipelineProperties(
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
                2L,
                3L,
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
        StreamContextRegistry shortRegistry = new StreamContextRegistry();
        orchestrator = new VoiceProcessingOrchestrator(
                conversationService,
                speechSynthesisService,
                twilioTTSFallbackService,
                callRepository,
                sessionRepository,
                shortTimeouts,
                callEscalationService,
                eventPublisher,
                twilioMarkTracker,
                shortRegistry
        );
        CallTimeoutHandler shortTimeoutHandler = new CallTimeoutHandler(
                shortRegistry,
                speechSynthesisService,
                twilioTTSFallbackService,
                shortTimeouts,
                eventPublisher,
                twilioMarkTracker
        );

        // Initialize
        orchestrator.initializePipeline(streamSid, testCall.getId());
        orchestrator.sendInitialGreeting(streamSid, tenantId, conversation.getId());

        // Stage 1: User asks question
        String utterance1 = "Do you offer online consultations?";
        ConversationResponse response1 = ConversationResponse.of(
                conversation.getId(),
                "Tak, oferujemy konsultacje online. Czy chciałby Pan umówić taką wizytę?",
                ConversationAction.PROVIDE_INFORMATION,
                ConversationState.INFO_QUERY,
                false,
                new HashMap<>(),
                0.0
        );

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId),
                eq(conversation.getId()),
                eq(utterance1)
        )).thenReturn(Result.success(response1));

        orchestrator.processTranscript(streamSid, utterance1, 0.91);

        // Stage 2: Simulate silence - wait for silence timeout
        Thread.sleep(2500); // Wait > 2s for silence detection

        // Trigger scheduled silence check manually
        shortTimeoutHandler.checkSilenceTimeouts();

        // Verify silence prompt was sent
        verify(speechSynthesisService).speak(
                eq(streamSid),
                contains("Czy jesteś tam")
        );

        // Stage 3: User responds after prompt - conversation continues
        reset(speechSynthesisService);
        when(speechSynthesisService.speak(anyString(), anyString()))
                .thenReturn(Result.success(null));

        String utterance2 = "Yes, I'm here. I'd like to book an online consultation";
        ConversationResponse response2 = ConversationResponse.of(
                conversation.getId(),
                "Doskonale! Na kiedy chciałby Pan umówić konsultację online?",
                ConversationAction.CONTINUE_SLOT_FILLING,
                ConversationState.SLOT_FILLING,
                false,
                new HashMap<>(),
                0.0
        );

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId),
                eq(conversation.getId()),
                eq(utterance2)
        )).thenReturn(Result.success(response2));

        Result<ConversationResponse> result2 = orchestrator.processTranscript(
                streamSid,
                utterance2,
                0.94
        );

        assertThat(result2.isSuccess()).isTrue();
        assertThat(result2.getValue()).isPresent();
        assertThat(result2.getValue().get().currentState()).isEqualTo(ConversationState.SLOT_FILLING);

        // Verify conversation recovered and continued normally
        verify(speechSynthesisService).speak(
                eq(streamSid),
                contains("Na kiedy")
        );

        orchestrator.finalizePipeline(streamSid);
    }

    @Test
    @DisplayName("E2E: Complex conversation with multiple state transitions")
    void testComplexConversationWithMultipleStates() {
        // Initialize
        orchestrator.initializePipeline(streamSid, testCall.getId());
        orchestrator.sendInitialGreeting(streamSid, tenantId, conversation.getId());

        // Stage 1: INFO_QUERY - User asks about services
        String utterance1 = "What services do you offer?";
        ConversationResponse response1 = ConversationResponse.of(
                conversation.getId(),
                "Oferujemy konsultacje, badania diagnostyczne i leczenie specjalistyczne. Czym się Pan interesuje?",
                ConversationAction.PROVIDE_INFORMATION,
                ConversationState.INFO_QUERY,
                false,
                new HashMap<>(),
                0.0
        );

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId),
                eq(conversation.getId()),
                eq(utterance1)
        )).thenReturn(Result.success(response1));

        Result<ConversationResponse> result1 = orchestrator.processTranscript(streamSid, utterance1, 0.89);
        assertThat(result1.getValue()).isPresent();
        assertThat(result1.getValue().get().currentState()).isEqualTo(ConversationState.INFO_QUERY);

        // Stage 2: Transition to APPOINTMENT_BOOKING
        String utterance2 = "I'd like to book a diagnostic test";
        ConversationResponse response2 = ConversationResponse.of(
                conversation.getId(),
                "Rozumiem, chce Pan umówić badanie diagnostyczne. Czy ma Pan skierowanie od lekarza?",
                ConversationAction.CONTINUE_SLOT_FILLING,
                ConversationState.SLOT_FILLING,
                false,
                Map.of("service_type", "diagnostic"),
                0.0
        );

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId),
                eq(conversation.getId()),
                eq(utterance2)
        )).thenReturn(Result.success(response2));

        Result<ConversationResponse> result2 = orchestrator.processTranscript(streamSid, utterance2, 0.93);
        assertThat(result2.getValue()).isPresent();
        assertThat(result2.getValue().get().currentState()).isEqualTo(ConversationState.SLOT_FILLING);

        // Stage 3: User provides additional info
        String utterance3 = "Yes, I have a referral";
        ConversationResponse response3 = ConversationResponse.of(
                conversation.getId(),
                "Świetnie. Na kiedy chciałby Pan umówić badanie?",
                ConversationAction.CONTINUE_SLOT_FILLING,
                ConversationState.SLOT_FILLING,
                false,
                Map.of("has_referral", "true"),
                0.0
        );

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId),
                eq(conversation.getId()),
                eq(utterance3)
        )).thenReturn(Result.success(response3));

        Result<ConversationResponse> result3 = orchestrator.processTranscript(streamSid, utterance3, 0.96);
        assertThat(result3.getValue()).isPresent();
        assertThat(result3.getValue().get().currentState()).isEqualTo(ConversationState.SLOT_FILLING);

        // Stage 4: User realizes they need to check calendar - asks for info first
        String utterance4 = "Wait, what dates do you have available next week?";
        ConversationResponse response4 = ConversationResponse.of(
                conversation.getId(),
                "W przyszłym tygodniu mamy dostępne terminy w poniedziałek, środę i piątek.",
                ConversationAction.PROVIDE_INFORMATION,
                ConversationState.INFO_QUERY,
                false,
                Map.of("available_days", "Mon,Wed,Fri"),
                0.0
        );

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId),
                eq(conversation.getId()),
                eq(utterance4)
        )).thenReturn(Result.success(response4));

        Result<ConversationResponse> result4 = orchestrator.processTranscript(streamSid, utterance4, 0.90);
        assertThat(result4.getValue()).isPresent();
        assertThat(result4.getValue().get().currentState()).isEqualTo(ConversationState.INFO_QUERY);

        // Stage 5: Back to booking
        String utterance5 = "I'll take Monday at 10 AM";
        ConversationResponse response5 = ConversationResponse.of(
                conversation.getId(),
                "Doskonale! Zarezerwowałem badanie na poniedziałek o 10:00. Potwierdź proszę.",
                ConversationAction.PROCEED_TO_CONFIRMATION,
                ConversationState.SLOT_FILLING,
                false,
                Map.of("proposed_time", "Monday 10:00"),
                0.0
        );

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId),
                eq(conversation.getId()),
                eq(utterance5)
        )).thenReturn(Result.success(response5));

        Result<ConversationResponse> result5 = orchestrator.processTranscript(streamSid, utterance5, 0.95);
        assertThat(result5.getValue()).isPresent();
        assertThat(result5.getValue().get().action()).isEqualTo(ConversationAction.PROCEED_TO_CONFIRMATION);

        // Stage 6: Confirmation
        String utterance6 = "Yes, that's perfect";
        ConversationResponse response6 = ConversationResponse.of(
                conversation.getId(),
                "Świetnie! Wizyta została potwierdzona. Otrzyma Pan SMS z potwierdzeniem.",
                ConversationAction.EXECUTE_BOOKING,
                ConversationState.CONFIRMATION,
                false,
                Map.of("confirmation_sent", "true"),
                0.0
        );

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId),
                eq(conversation.getId()),
                eq(utterance6)
        )).thenReturn(Result.success(response6));

        Result<ConversationResponse> result6 = orchestrator.processTranscript(streamSid, utterance6, 0.97);
        assertThat(result6.getValue()).isPresent();
        assertThat(result6.getValue().get().currentState()).isEqualTo(ConversationState.CONFIRMATION);
        assertThat(result6.getValue().get().action()).isEqualTo(ConversationAction.EXECUTE_BOOKING);

        // Stage 7: Goodbye
        String utterance7 = "Thank you, goodbye";
        ConversationResponse response7 = ConversationResponse.of(
                conversation.getId(),
                "Dziękuję za rozmowę. Do widzenia!",
                ConversationAction.END_CONVERSATION,
                ConversationState.GOODBYE,
                false,
                new HashMap<>(),
                0.0
        );

        when(conversationService.processUtteranceWithOrchestration(
                eq(tenantId),
                eq(conversation.getId()),
                eq(utterance7)
        )).thenReturn(Result.success(response7));

        Result<ConversationResponse> result7 = orchestrator.processTranscript(streamSid, utterance7, 0.98);
        assertThat(result7.getValue()).isPresent();
        assertThat(result7.getValue().get().currentState()).isEqualTo(ConversationState.GOODBYE);

        orchestrator.finalizePipeline(streamSid);

        // Verify complete flow with multiple state transitions
        verify(conversationService, times(7)).processUtteranceWithOrchestration(any(), any(), any());
        verify(callEscalationService, never()).executeEscalation(any(), any(), any());
    }

    @Test
    @DisplayName("E2E: Conversation flow metrics are tracked correctly throughout")
    void testMetricsTrackingThroughoutConversation() {
        // Initialize and get initial metrics
        orchestrator.initializePipeline(streamSid, testCall.getId());

        Optional<VoiceProcessingMetrics> initialMetrics = orchestrator.getMetrics(streamSid);
        assertThat(initialMetrics).isPresent();
        assertThat(initialMetrics.get().getPipelineCompletedCount()).isEqualTo(0);

        // Send greeting
        orchestrator.sendInitialGreeting(streamSid, tenantId, conversation.getId());

        // Process multiple utterances
        for (int i = 1; i <= 5; i++) {
            String utterance = "Utterance number " + i;
            ConversationResponse response = ConversationResponse.of(
                    conversation.getId(),
                    "Response " + i,
                    ConversationAction.PROVIDE_INFORMATION,
                    ConversationState.INFO_QUERY,
                    false,
                    new HashMap<>(),
                    0.0
            );

            when(conversationService.processUtteranceWithOrchestration(
                    eq(tenantId),
                    eq(conversation.getId()),
                    eq(utterance)
            )).thenReturn(Result.success(response));

            orchestrator.processTranscript(streamSid, utterance, 0.90);
        }

        // Check final metrics
        Optional<VoiceProcessingMetrics> finalMetrics = orchestrator.getMetrics(streamSid);
        assertThat(finalMetrics).isPresent();
        assertThat(finalMetrics.get().getPipelineCompletedCount()).isEqualTo(5);
        assertThat(finalMetrics.get().getStreamSid()).isEqualTo(streamSid);

        orchestrator.finalizePipeline(streamSid);

        // After finalization, metrics should be cleaned up
        Optional<VoiceProcessingMetrics> afterCleanup = orchestrator.getMetrics(streamSid);
        assertThat(afterCleanup).isEmpty();
    }
}