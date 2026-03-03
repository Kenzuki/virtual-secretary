package com.worksphere.secretary.conversation.integration;

import com.worksphere.secretary.conversation.config.ConversationMessageProperties;
import com.worksphere.secretary.conversation.config.ConversationProperties;
import com.worksphere.secretary.conversation.domain.model.*;
import com.worksphere.secretary.conversation.domain.service.*;
import com.worksphere.secretary.conversation.domain.service.nlu.NLUResult;
import com.worksphere.secretary.conversation.domain.service.nlu.NaturalLanguageUnderstanding;
import com.worksphere.secretary.conversation.infrastructure.nlu.StubNaturalLanguageUnderstanding;
import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Integration test for ConversationOrchestrator with all components.
 * <p>
 * Tests full conversation flows from user utterance to orchestration result.
 */
class ConversationOrchestratorIntegrationTest {

    private ConversationOrchestrator orchestrator;
    private NaturalLanguageUnderstanding nlu;
    private TenantId tenantId;

    @BeforeEach
    void setUp() {
        // Real implementations
        ConversationMessageProperties messages = ConversationMessageProperties.withDefaults();
        SlotFillingEngine slotFillingEngine = new DefaultSlotFillingEngine();
        ClarificationStrategy clarificationStrategy = new DefaultClarificationStrategy(messages);
        nlu = new StubNaturalLanguageUnderstanding();

        // Mock SlotValidator (would require real implementation in full integration test)
        SlotValidator slotValidator = mock(SlotValidator.class);
        when(slotValidator.validateSlots(any(), any(), any()))
            .thenReturn(Result.success(ConversationSlot.empty()));

        orchestrator = new DefaultConversationOrchestrator(
            slotFillingEngine,
            clarificationStrategy,
            slotValidator,
            new ConversationProperties(),
            messages
        );

        tenantId = TenantId.generate();
    }

    @Test
    @DisplayName("Full booking flow: greeting -> slot-filling step-by-step -> confirmation")
    void testFullBookingFlow_SlotBySlot() {
        UUID conversationId = UUID.randomUUID();
        Conversation conversation = Conversation.start(conversationId, CallerId.of("+1234567890"));

        // Step 1: User greeting
        Result<NLUResult> nluResult1 = nlu.analyze("Hello", conversation.getContext(3), tenantId);
        Result<OrchestrationResult> orchResult1 = orchestrator.processUtterance(
            conversation,
            "Hello",
            nluResult1.getValue().orElseThrow()
        );

        assertThat(orchResult1.isSuccess()).isTrue();
        OrchestrationResult result1 = orchResult1.getValue().orElseThrow();
        assertThat(result1.action()).isEqualTo(ConversationAction.WAIT);
        assertThat(result1.responseText()).contains("Dzień dobry");

        // Step 2: User expresses booking intent
        Result<NLUResult> nluResult2 = nlu.analyze(
            "I want to book an appointment",
            conversation.getContext(3),
            tenantId
        );
        Result<OrchestrationResult> orchResult2 = orchestrator.processUtterance(
            conversation,
            "I want to book an appointment",
            nluResult2.getValue().orElseThrow()
        );

        assertThat(orchResult2.isSuccess()).isTrue();
        OrchestrationResult result2 = orchResult2.getValue().orElseThrow();
        assertThat(result2.action()).isEqualTo(ConversationAction.CONTINUE_SLOT_FILLING);
        assertThat(result2.suggestedState()).isEqualTo(ConversationState.SLOT_FILLING);
        // Should ask for SERVICE_TYPE first (highest priority)
        assertThat(result2.responseText()).containsAnyOf(
            "Jakiego rodzaju usługa",
            "usługa"
        );

        // Simulate slot accumulation: user provides service type
        conversation.addUserTurn(
            "I want to book an appointment",
            Intent.of(IntentType.BOOK_APPOINTMENT),
            Map.of(ConversationSlot.SERVICE_TYPE, "haircut"),
            Confidence.of(0.8)
        );

        // Step 3: Next slot - datetime
        NLUResult nluResult3 = NLUResult.of(
            Intent.of(IntentType.BOOK_APPOINTMENT),
            Map.of(ConversationSlot.DATETIME_ISO, "2026-02-04T14:00:00"),
            Confidence.of(0.8)
        );
        Result<OrchestrationResult> orchResult3 = orchestrator.processUtterance(
            conversation,
            "Tomorrow at 2pm",
            nluResult3
        );

        assertThat(orchResult3.isSuccess()).isTrue();
        OrchestrationResult result3 = orchResult3.getValue().orElseThrow();
        assertThat(result3.action()).isEqualTo(ConversationAction.CONTINUE_SLOT_FILLING);
        // Should ask for next slot (CUSTOMER_NAME)
        assertThat(result3.responseText()).containsAnyOf("Jak mam się", "zwracać");

        // Simulate accumulated slots
        conversation.addUserTurn(
            "Tomorrow at 2pm",
            Intent.of(IntentType.BOOK_APPOINTMENT),
            Map.of(ConversationSlot.DATETIME_ISO, "2026-02-04T14:00:00"),
            Confidence.of(0.8)
        );

        // Step 4: Provide name
        NLUResult nluResult4 = NLUResult.of(
            Intent.of(IntentType.BOOK_APPOINTMENT),
            Map.of(ConversationSlot.CUSTOMER_NAME, "John Smith"),
            Confidence.of(0.8)
        );
        Result<OrchestrationResult> orchResult4 = orchestrator.processUtterance(
            conversation,
            "John Smith",
            nluResult4
        );

        assertThat(orchResult4.isSuccess()).isTrue();
        OrchestrationResult result4 = orchResult4.getValue().orElseThrow();
        assertThat(result4.action()).isEqualTo(ConversationAction.CONTINUE_SLOT_FILLING);
        // Should ask for last slot (CUSTOMER_PHONE)
        assertThat(result4.responseText()).containsAnyOf("telefonu", "numer");

        // Step 5: Provide phone - all slots complete
        conversation.addUserTurn(
            "John Smith",
            Intent.of(IntentType.BOOK_APPOINTMENT),
            Map.of(ConversationSlot.CUSTOMER_NAME, "John Smith"),
            Confidence.of(0.8)
        );

        NLUResult nluResult5 = NLUResult.of(
            Intent.of(IntentType.BOOK_APPOINTMENT),
            Map.of(ConversationSlot.CUSTOMER_PHONE, "555-1234"),
            Confidence.of(0.8)
        );
        Result<OrchestrationResult> orchResult5 = orchestrator.processUtterance(
            conversation,
            "555-1234",
            nluResult5
        );

        assertThat(orchResult5.isSuccess()).isTrue();
        OrchestrationResult result5 = orchResult5.getValue().orElseThrow();
        assertThat(result5.action()).isEqualTo(ConversationAction.PROCEED_TO_CONFIRMATION);
        assertThat(result5.suggestedState()).isEqualTo(ConversationState.CONFIRMATION);
        assertThat(result5.responseText()).containsAnyOf("Świetnie", "informacje", "potwierdzę");
    }

    @Test
    @DisplayName("Low confidence flow: escalation when confidence < 0.3")
    void testLowConfidenceFlow_Escalation() {
        Conversation conversation = Conversation.start(UUID.randomUUID(), CallerId.of("+1234567890"));

        // Very low confidence utterance
        NLUResult lowConfidenceResult = NLUResult.of(
            Intent.of(IntentType.BOOK_APPOINTMENT),
            Map.of(),
            Confidence.of(0.2) // Very low
        );

        Result<OrchestrationResult> orchResult = orchestrator.processUtterance(
            conversation,
            "mumble mumble unclear",
            lowConfidenceResult
        );

        assertThat(orchResult.isSuccess()).isTrue();
        OrchestrationResult result = orchResult.getValue().orElseThrow();
        assertThat(result.action()).isEqualTo(ConversationAction.ESCALATE);
        assertThat(result.suggestedState()).isEqualTo(ConversationState.ESCALATION);
        assertThat(result.responseText()).containsAnyOf("Mam trudności", "pracowników", "zrozumiem");
    }

    @Test
    @DisplayName("Greeting and goodbye flow")
    void testGreetingGoodbyeFlow() {
        Conversation conversation = Conversation.start(UUID.randomUUID(), CallerId.of("+1234567890"));

        // Greeting
        Result<NLUResult> greetingNlu = nlu.analyze("Hello", conversation.getContext(3), tenantId);
        Result<OrchestrationResult> greetingOrch = orchestrator.processUtterance(
            conversation,
            "Hello",
            greetingNlu.getValue().orElseThrow()
        );

        assertThat(greetingOrch.isSuccess()).isTrue();
        assertThat(greetingOrch.getValue().orElseThrow().action())
            .isEqualTo(ConversationAction.WAIT);

        // Goodbye
        Result<NLUResult> goodbyeNlu = nlu.analyze("Goodbye", conversation.getContext(3), tenantId);
        Result<OrchestrationResult> goodbyeOrch = orchestrator.processUtterance(
            conversation,
            "Goodbye",
            goodbyeNlu.getValue().orElseThrow()
        );

        assertThat(goodbyeOrch.isSuccess()).isTrue();
        OrchestrationResult goodbyeResult = goodbyeOrch.getValue().orElseThrow();
        assertThat(goodbyeResult.action()).isEqualTo(ConversationAction.END_CONVERSATION);
        assertThat(goodbyeResult.suggestedState()).isEqualTo(ConversationState.GOODBYE);
    }

    @Test
    @DisplayName("Informational query flow")
    void testInformationalQuery() {
        Conversation conversation = Conversation.start(UUID.randomUUID(), CallerId.of("+1234567890"));

        // Ask about hours
        Result<NLUResult> nluResult = nlu.analyze(
            "What are your hours?",
            conversation.getContext(3),
            tenantId
        );
        Result<OrchestrationResult> orchResult = orchestrator.processUtterance(
            conversation,
            "What are your hours?",
            nluResult.getValue().orElseThrow()
        );

        assertThat(orchResult.isSuccess()).isTrue();
        OrchestrationResult result = orchResult.getValue().orElseThrow();
        assertThat(result.action()).isEqualTo(ConversationAction.PROVIDE_INFORMATION);
        assertThat(result.suggestedState()).isEqualTo(ConversationState.INFO_QUERY);
    }

    @Test
    @DisplayName("Reschedule intent should require datetime and phone")
    void testRescheduleFlow() {
        Conversation conversation = Conversation.start(UUID.randomUUID(), CallerId.of("+1234567890"));

        // User wants to reschedule
        Result<NLUResult> nluResult = nlu.analyze(
            "I need to reschedule",
            conversation.getContext(3),
            tenantId
        );
        Result<OrchestrationResult> orchResult = orchestrator.processUtterance(
            conversation,
            "I need to reschedule",
            nluResult.getValue().orElseThrow()
        );

        assertThat(orchResult.isSuccess()).isTrue();
        OrchestrationResult result = orchResult.getValue().orElseThrow();
        assertThat(result.action()).isEqualTo(ConversationAction.CONTINUE_SLOT_FILLING);
        assertThat(result.suggestedState()).isEqualTo(ConversationState.SLOT_FILLING);
        // Should ask for one of the required slots (datetime or phone)
        assertThat(result.requiresClarification()).isFalse(); // It's slot-filling, not clarification
    }
}
