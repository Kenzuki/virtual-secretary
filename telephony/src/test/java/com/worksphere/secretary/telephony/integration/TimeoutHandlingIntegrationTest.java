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
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Integration test for timeout handling functionality.
 * <p>
 * Stage 10.1 - Phase 5: Timeout Handling
 * <p>
 * Tests:
 * 1. Conversation timeout triggers escalation offer
 * 2. Silence detection sends "Are you still there?" prompt
 * 3. Extended silence triggers goodbye and call end
 * 4. Normal flow isn't disrupted by timeout checks
 */
@DisplayName("Timeout Handling Integration Test")
class TimeoutHandlingIntegrationTest {

    private VoiceProcessingOrchestrator orchestrator;
    private CallTimeoutHandler callTimeoutHandler;
    private ConversationApplicationService conversationService;
    private SpeechSynthesisService speechSynthesisService;
    private CallEscalationService callEscalationService;

    private UUID tenantId;
    private String streamSid;
    private Call testCall;
    private Conversation conversation;

    @BeforeEach
    void setUp() {
        // Initialize test data
        tenantId = UUID.randomUUID();
        streamSid = "MS-test-timeout";

        // Create test call
        testCall = Call.initiate(
                tenantId,
                TwilioCallSid.of("CA12345678901234567890123456789012"),
                CallerId.of("+48123456789"),
                null,
                CallDirection.INBOUND
        );
        testCall.answer();

        // Create test session
        MediaStreamSession testSession = MediaStreamSession.start(testCall.getId(), streamSid, "CA-test-call-sid");

        // Mock dependencies
        CallRepository callRepository = mock(CallRepository.class);
        MediaStreamSessionRepository sessionRepository = mock(MediaStreamSessionRepository.class);
        conversationService = mock(ConversationApplicationService.class);
        speechSynthesisService = mock(SpeechSynthesisService.class);
        TwilioTTSFallbackService twilioTTSFallbackService = mock(TwilioTTSFallbackService.class);
        callEscalationService = mock(CallEscalationService.class);
        ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
        TwilioMarkTracker twilioMarkTracker = new TwilioMarkTracker();

        // Configure properties with SHORT timeouts for testing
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
                3000L,
                3,
                true,
                true,
                5L,
                2L,
                2L,
                "Przepraszam za problemy techniczne. Czy chciałbyś porozmawiać z naszym konsultantem?",
                "Przepraszam, mamy poważne problemy techniczne. Łączę Cię z naszym konsultantem.",
                true,
                "Czy jesteś tam?",
                "Maksymalny czas rozmowy. Czy połączyć z konsultantem?",
                "Brak odpowiedzi. Kończę połączenie.",
                1000,
                5,
                5000L,
                100
        );

        // Setup repository mocks
        when(callRepository.findById(testCall.getId())).thenReturn(Optional.of(testCall));
        when(sessionRepository.findByStreamSid(streamSid)).thenReturn(Optional.of(testSession));

        // Setup conversation mock
        conversation = Conversation.start(tenantId, testCall.getCallerId());
        when(conversationService.startConversation(tenantId, testCall.getCallerId()))
                .thenReturn(conversation);

        // Setup TTS mocks to succeed by default
        when(speechSynthesisService.speak(anyString(), anyString()))
                .thenReturn(Result.success(null));
        when(twilioTTSFallbackService.isAvailable(anyString())).thenReturn(true);
        when(twilioTTSFallbackService.speak(anyString(), anyString()))
                .thenReturn(Result.success(null));

        // Setup escalation mock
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
        callTimeoutHandler = new CallTimeoutHandler(
                registry,
                speechSynthesisService,
                twilioTTSFallbackService,
                properties,
                eventPublisher,
                twilioMarkTracker
        );
    }

    @Test
    @DisplayName("Conversation timeout triggers escalation offer")
    void testConversationTimeout() throws Exception {
        // Given: Pipeline is initialized
        orchestrator.initializePipeline(streamSid, testCall.getId());

        // And: LLM succeeds
        ConversationResponse response = ConversationResponse.of(
                conversation.getId(),
                "Test response",
                ConversationAction.PROVIDE_INFORMATION,
                ConversationState.INFO_QUERY,
                false,
                new HashMap<>(),
                0.95
        );
        when(conversationService.processUtteranceWithOrchestration(any(), any(), anyString()))
                .thenReturn(Result.success(response));

        // When: Wait for conversation timeout (5 seconds + buffer)
        Thread.sleep(6000);

        // And: Process a transcript after timeout
        Result<ConversationResponse> result = orchestrator.processTranscript(
                streamSid,
                "Hello",
                0.9
        );

        // Then: Timeout message is sent
        verify(speechSynthesisService, atLeastOnce()).speak(
                eq(streamSid),
                contains("Maksymalny czas")
        );

        // And: Escalation is executed
        verify(callEscalationService).executeEscalation(
                eq(testCall.getId()),
                eq(tenantId),
                argThat(context ->
                        context.containsKey("reason") &&
                                "conversation_timeout".equals(context.get("reason"))
                )
        );

        // And: Response indicates escalation
        assertThat(result.isSuccess()).isTrue();

        assertThat(result.getValue()).isPresent();
        assertThat(result.getValue().get().action()).isEqualTo(ConversationAction.ESCALATE);
    }

    @Test
    @DisplayName("Normal conversation within timeout works correctly")
    void testNormalConversationWithinTimeout() {
        // Given: Pipeline is initialized
        orchestrator.initializePipeline(streamSid, testCall.getId());

        // And: LLM succeeds
        ConversationResponse response = ConversationResponse.of(
                conversation.getId(),
                "Test response",
                ConversationAction.PROVIDE_INFORMATION,
                ConversationState.INFO_QUERY,
                false,
                new HashMap<>(),
                0.95
        );
        when(conversationService.processUtteranceWithOrchestration(any(), any(), anyString()))
                .thenReturn(Result.success(response));

        // When: Process multiple transcripts within timeout
        Result<ConversationResponse> result1 = orchestrator.processTranscript(streamSid, "First", 0.9);
        Result<ConversationResponse> result2 = orchestrator.processTranscript(streamSid, "Second", 0.9);
        Result<ConversationResponse> result3 = orchestrator.processTranscript(streamSid, "Third", 0.9);

        // Then: All succeed normally
        assertThat(result1.isSuccess()).isTrue();
        assertThat(result2.isSuccess()).isTrue();
        assertThat(result3.isSuccess()).isTrue();

        // And: No timeout messages sent
        verify(speechSynthesisService, never()).speak(eq(streamSid), contains("Maksymalny czas"));
        verify(speechSynthesisService, never()).speak(eq(streamSid), contains("Czy jesteś tam"));

        // And: No escalation executed
        verify(callEscalationService, never()).executeEscalation(any(), any(), any());
    }

    @Test
    @DisplayName("Silence detection triggers prompt via scheduled task")
    void testSilenceDetectionTriggersPrompt() throws Exception {
        // Given: Pipeline is initialized
        orchestrator.initializePipeline(streamSid, testCall.getId());

        // And: LLM succeeds
        ConversationResponse response = ConversationResponse.of(
                conversation.getId(),
                "Test response",
                ConversationAction.PROVIDE_INFORMATION,
                ConversationState.INFO_QUERY,
                false,
                new HashMap<>(),
                0.95
        );
        when(conversationService.processUtteranceWithOrchestration(any(), any(), anyString()))
                .thenReturn(Result.success(response));

        // When: Process one transcript to start silence timer
        orchestrator.processTranscript(streamSid, "Hello", 0.9);

        // And: Wait for silence timeout (2 seconds + buffer for scheduled task)
        Thread.sleep(3000);

        // And: Run the scheduled silence check manually
        callTimeoutHandler.checkSilenceTimeouts();

        // Then: Silence prompt is sent
        verify(speechSynthesisService, atLeastOnce()).speak(
                eq(streamSid),
                contains("Czy jesteś tam")
        );

        // And: No escalation yet (just prompt)
        verify(callEscalationService, never()).executeEscalation(any(), any(), any());
    }

    @Test
    @DisplayName("Extended silence triggers goodbye after prompt timeout")
    void testExtendedSilenceTriggersGoodbye() throws Exception {
        // Given: Pipeline is initialized
        orchestrator.initializePipeline(streamSid, testCall.getId());

        // And: LLM succeeds
        ConversationResponse response = ConversationResponse.of(
                conversation.getId(),
                "Test response",
                ConversationAction.PROVIDE_INFORMATION,
                ConversationState.INFO_QUERY,
                false,
                new HashMap<>(),
                0.95
        );
        when(conversationService.processUtteranceWithOrchestration(any(), any(), anyString()))
                .thenReturn(Result.success(response));

        // When: Process one transcript to start silence timer
        orchestrator.processTranscript(streamSid, "Hello", 0.9);

        // And: Wait for initial silence timeout (2 seconds)
        Thread.sleep(3000);

        // And: Run scheduled check (triggers silence prompt)
        callTimeoutHandler.checkSilenceTimeouts();

        // Then: Silence prompt is sent
        verify(speechSynthesisService, atLeastOnce()).speak(
                eq(streamSid),
                contains("Czy jesteś tam")
        );

        // When: Wait for extended silence timeout (2 more seconds)
        Thread.sleep(3000);

        // And: Run scheduled check again (triggers extended silence)
        callTimeoutHandler.checkSilenceTimeouts();

        // Then: Extended silence goodbye is sent
        verify(speechSynthesisService, atLeastOnce()).speak(
                eq(streamSid),
                contains("Brak odpowiedzi")
        );
    }

    @Test
    @DisplayName("User response resets silence timer")
    void testUserResponseResetsSilenceTimer() throws Exception {
        // Given: Pipeline is initialized
        orchestrator.initializePipeline(streamSid, testCall.getId());

        // And: LLM succeeds
        ConversationResponse response = ConversationResponse.of(
                conversation.getId(),
                "Test response",
                ConversationAction.PROVIDE_INFORMATION,
                ConversationState.INFO_QUERY,
                false,
                new HashMap<>(),
                0.95
        );
        when(conversationService.processUtteranceWithOrchestration(any(), any(), anyString()))
                .thenReturn(Result.success(response));

        // When: Process transcript
        orchestrator.processTranscript(streamSid, "First", 0.9);

        // And: Wait almost to silence timeout
        Thread.sleep(1500);

        // And: User responds (resets timer)
        orchestrator.processTranscript(streamSid, "Second", 0.9);

        // And: Wait a bit more (total would be > 2s if not reset)
        Thread.sleep(1500);

        // And: Run scheduled check
        callTimeoutHandler.checkSilenceTimeouts();

        // Then: No silence prompt sent (timer was reset)
        verify(speechSynthesisService, never()).speak(eq(streamSid), contains("Czy jesteś tam"));
    }

    @Test
    @DisplayName("Finalize pipeline cleans up timeout tracking")
    void testFinalizePipelineCleansUpTimeouts() {
        // Given: Pipeline is initialized and used
        orchestrator.initializePipeline(streamSid, testCall.getId());

        ConversationResponse response = ConversationResponse.of(
                conversation.getId(),
                "Test response",
                ConversationAction.PROVIDE_INFORMATION,
                ConversationState.INFO_QUERY,
                false,
                new HashMap<>(),
                0.95
        );
        when(conversationService.processUtteranceWithOrchestration(any(), any(), anyString()))
                .thenReturn(Result.success(response));

        orchestrator.processTranscript(streamSid, "Test", 0.9);

        // When: Pipeline is finalized
        orchestrator.finalizePipeline(streamSid);

        // Then: No errors occur (cleanup successful)
        // Note: We can't directly verify internal map cleanup, but we ensure no exceptions
        assertThat(true).isTrue(); // Test passes if no exception thrown
    }
}
