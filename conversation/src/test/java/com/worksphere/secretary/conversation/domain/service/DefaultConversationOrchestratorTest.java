package com.worksphere.secretary.conversation.domain.service;

import com.worksphere.secretary.conversation.config.ConversationMessageProperties;
import com.worksphere.secretary.conversation.config.ConversationProperties;
import com.worksphere.secretary.conversation.domain.model.*;
import com.worksphere.secretary.conversation.domain.service.nlu.NLUResult;
import com.worksphere.secretary.domain.core.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DefaultConversationOrchestratorTest {

    private DefaultConversationOrchestrator orchestrator;
    private SlotFillingEngine slotFillingEngine;
    private ClarificationStrategy clarificationStrategy;
    private SlotValidator slotValidator;

    @BeforeEach
    void setUp() {
        slotFillingEngine = mock(SlotFillingEngine.class);
        clarificationStrategy = mock(ClarificationStrategy.class);
        slotValidator = mock(SlotValidator.class);
        ConversationProperties properties = new ConversationProperties();
        orchestrator = new DefaultConversationOrchestrator(
            slotFillingEngine,
            clarificationStrategy,
            slotValidator,
            properties,
            ConversationMessageProperties.withDefaults()
        );
    }

    @Test
    @DisplayName("Should escalate when confidence is very low (< 0.3)")
    void testProcessUtterance_VeryLowConfidence_Escalates() {
        // Given
        Conversation conversation = Conversation.start(UUID.randomUUID(), CallerId.of("+1234567890"));
        NLUResult nluResult = NLUResult.of(
            Intent.of(IntentType.BOOK_APPOINTMENT),
            Map.of(),
            Confidence.of(0.2) // Very low confidence
        );

        // When
        Result<OrchestrationResult> result = orchestrator.processUtterance(
            conversation,
            "some unclear utterance",
            nluResult
        );

        // Then
        assertThat(result.isSuccess()).isTrue();
        OrchestrationResult orchResult = result.getValue().orElseThrow();
        assertThat(orchResult.action()).isEqualTo(ConversationAction.ESCALATE);
        assertThat(orchResult.suggestedState()).isEqualTo(ConversationState.ESCALATION);
    }

    @Test
    @DisplayName("Should request clarification when confidence is low (0.3-0.5)")
    void testProcessUtterance_LowConfidence_RequestsClarification() {
        // Given
        Conversation conversation = Conversation.start(UUID.randomUUID(), CallerId.of("+1234567890"));
        NLUResult nluResult = NLUResult.of(
            Intent.of(IntentType.BOOK_APPOINTMENT),
            Map.of(),
            Confidence.of(0.4) // Low confidence
        );

        ClarificationPrompt expectedPrompt = ClarificationPrompt.forLowConfidence(
            "Could you clarify?",
            "clarify_intent"
        );
        when(clarificationStrategy.generateIntentClarification(any(), any()))
            .thenReturn(expectedPrompt);

        // When
        Result<OrchestrationResult> result = orchestrator.processUtterance(
            conversation,
            "maybe book?",
            nluResult
        );

        // Then
        assertThat(result.isSuccess()).isTrue();
        OrchestrationResult orchResult = result.getValue().orElseThrow();
        assertThat(orchResult.action()).isEqualTo(ConversationAction.REQUEST_CLARIFICATION);
        assertThat(orchResult.requiresClarification()).isTrue();
    }

    @Test
    @DisplayName("Should end conversation on GOODBYE intent")
    void testProcessUtterance_TerminalIntent_EndsConversation() {
        // Given
        Conversation conversation = Conversation.start(UUID.randomUUID(), CallerId.of("+1234567890"));
        NLUResult nluResult = NLUResult.withResponse(
            Intent.of(IntentType.GOODBYE),
            Map.of(),
            Confidence.of(0.9),
            "Thank you for calling!"
        );

        // When
        Result<OrchestrationResult> result = orchestrator.processUtterance(
            conversation,
            "goodbye",
            nluResult
        );

        // Then
        assertThat(result.isSuccess()).isTrue();
        OrchestrationResult orchResult = result.getValue().orElseThrow();
        assertThat(orchResult.action()).isEqualTo(ConversationAction.END_CONVERSATION);
        assertThat(orchResult.suggestedState()).isEqualTo(ConversationState.GOODBYE);
        assertThat(orchResult.responseText()).contains("Thank you");
    }

    @Test
    @DisplayName("Should return WAIT action on GREETING intent")
    void testProcessUtterance_GreetingIntent_ProvidesInformation() {
        // Given
        Conversation conversation = Conversation.start(UUID.randomUUID(), CallerId.of("+1234567890"));
        NLUResult nluResult = NLUResult.withResponse(
            Intent.of(IntentType.GREETING),
            Map.of(),
            Confidence.of(0.9),
            "Hello! How can I help you?"
        );

        // When
        Result<OrchestrationResult> result = orchestrator.processUtterance(
            conversation,
            "hello",
            nluResult
        );

        // Then
        assertThat(result.isSuccess()).isTrue();
        OrchestrationResult orchResult = result.getValue().orElseThrow();
        assertThat(orchResult.action()).isEqualTo(ConversationAction.WAIT);
        assertThat(orchResult.responseText()).contains("Hello");
    }

    @Test
    @DisplayName("Should continue slot-filling when slots are incomplete")
    void testProcessUtterance_BookingIntent_IncompleteSlots() {
        // Given
        Conversation conversation = Conversation.start(UUID.randomUUID(), CallerId.of("+1234567890"));
        NLUResult nluResult = NLUResult.of(
            Intent.of(IntentType.BOOK_APPOINTMENT),
            Map.of(ConversationSlot.SERVICE_TYPE, "haircut"),
            Confidence.of(0.8)
        );

        // Mock slot filling engine
        when(slotFillingEngine.identifyMissingSlots(any(), any()))
            .thenReturn(java.util.List.of(
                ConversationSlot.DATETIME_ISO,
                ConversationSlot.CUSTOMER_NAME,
                ConversationSlot.CUSTOMER_PHONE
            ));
        when(slotFillingEngine.determineNextSlotToRequest(any(), any()))
            .thenReturn(ConversationSlot.DATETIME_ISO);

        // Mock validator to succeed
        when(slotValidator.validateSlots(any(), any(), any()))
            .thenReturn(Result.success(ConversationSlot.of(Map.of())));

        // Mock clarification strategy
        ClarificationPrompt prompt = ClarificationPrompt.forMissingSlot(
            ConversationSlot.DATETIME_ISO,
            "When would you like to schedule this?",
            "continue_slot_filling"
        );
        when(clarificationStrategy.generateSlotClarification(any(), any(), any()))
            .thenReturn(prompt);

        // When
        Result<OrchestrationResult> result = orchestrator.processUtterance(
            conversation,
            "I want a haircut",
            nluResult
        );

        // Then
        assertThat(result.isSuccess()).isTrue();
        OrchestrationResult orchResult = result.getValue().orElseThrow();
        assertThat(orchResult.action()).isEqualTo(ConversationAction.CONTINUE_SLOT_FILLING);
        assertThat(orchResult.suggestedState()).isEqualTo(ConversationState.SLOT_FILLING);
    }

    @Test
    @DisplayName("Should proceed to confirmation when all slots are filled")
    void testProcessUtterance_BookingIntent_CompleteSlots() {
        // Given
        Conversation conversation = Conversation.start(UUID.randomUUID(), CallerId.of("+1234567890"));
        NLUResult nluResult = NLUResult.of(
            Intent.of(IntentType.BOOK_APPOINTMENT),
            Map.of(
                ConversationSlot.SERVICE_TYPE, "haircut",
                ConversationSlot.DATETIME_ISO, "2026-02-04T14:00:00",
                ConversationSlot.CUSTOMER_NAME, "John Smith",
                ConversationSlot.CUSTOMER_PHONE, "555-1234"
            ),
            Confidence.of(0.8)
        );

        // Mock slot filling engine - all slots filled
        when(slotFillingEngine.identifyMissingSlots(any(), any()))
            .thenReturn(java.util.List.of()); // Empty = complete

        // Mock validator to succeed
        when(slotValidator.validateSlots(any(), any(), any()))
            .thenReturn(Result.success(ConversationSlot.of(Map.of())));

        // When
        Result<OrchestrationResult> result = orchestrator.processUtterance(
            conversation,
            "John Smith at 555-1234",
            nluResult
        );

        // Then
        assertThat(result.isSuccess()).isTrue();
        OrchestrationResult orchResult = result.getValue().orElseThrow();
        assertThat(orchResult.action()).isEqualTo(ConversationAction.PROCEED_TO_CONFIRMATION);
        assertThat(orchResult.suggestedState()).isEqualTo(ConversationState.CONFIRMATION);
    }

    @Test
    @DisplayName("Should determine EXECUTE_BOOKING action when ready")
    void testDetermineNextAction_ReadyToExecute() {
        // Given
        UUID tenantId = UUID.randomUUID();
        Conversation conversation = Conversation.start(tenantId, CallerId.of("+1234567890"));
        conversation.transitionTo(ConversationState.CONFIRMATION);

        Intent bookingIntent = Intent.of(IntentType.BOOK_APPOINTMENT);
        ConversationSlot completeSlots = ConversationSlot.of(Map.of(
            ConversationSlot.SERVICE_TYPE, "haircut",
            ConversationSlot.DATETIME_ISO, "2026-02-04T14:00:00",
            ConversationSlot.CUSTOMER_NAME, "John Smith",
            ConversationSlot.CUSTOMER_PHONE, "555-1234"
        ));

        conversation.addUserTurn("book a haircut", bookingIntent, completeSlots.asMap(), Confidence.of(0.8));

        // Mock slot filling engine
        when(slotFillingEngine.isSlotFillingComplete(eq(bookingIntent), any()))
            .thenReturn(true);

        // Mock validator
        when(slotValidator.validateSlots(any(), any(), any()))
            .thenReturn(Result.success(completeSlots));

        // When
        ConversationAction action = orchestrator.determineNextAction(conversation);

        // Then
        assertThat(action).isEqualTo(ConversationAction.EXECUTE_BOOKING);
    }

    @Test
    @DisplayName("Should return true when ready to execute booking")
    void testIsReadyToExecute_True() {
        // Given
        UUID tenantId = UUID.randomUUID();
        Conversation conversation = Conversation.start(tenantId, CallerId.of("+1234567890"));

        Intent bookingIntent = Intent.of(IntentType.BOOK_APPOINTMENT);
        ConversationSlot completeSlots = ConversationSlot.of(Map.of(
            ConversationSlot.SERVICE_TYPE, "haircut",
            ConversationSlot.DATETIME_ISO, "2026-02-04T14:00:00",
            ConversationSlot.CUSTOMER_NAME, "John Smith",
            ConversationSlot.CUSTOMER_PHONE, "555-1234"
        ));

        conversation.addUserTurn("book a haircut", bookingIntent, completeSlots.asMap(), Confidence.of(0.8));

        // Mock slot filling engine
        when(slotFillingEngine.isSlotFillingComplete(eq(bookingIntent), any()))
            .thenReturn(true);

        // Mock validator
        when(slotValidator.validateSlots(any(), any(), any()))
            .thenReturn(Result.success(completeSlots));

        // When
        boolean ready = orchestrator.isReadyToExecute(conversation);

        // Then
        assertThat(ready).isTrue();
    }

    @Test
    @DisplayName("Should return false when slots are incomplete")
    void testIsReadyToExecute_False_IncompleteSlots() {
        // Given
        UUID tenantId = UUID.randomUUID();
        Conversation conversation = Conversation.start(tenantId, CallerId.of("+1234567890"));

        Intent bookingIntent = Intent.of(IntentType.BOOK_APPOINTMENT);
        ConversationSlot partialSlots = ConversationSlot.of(Map.of(
            ConversationSlot.SERVICE_TYPE, "haircut"
        ));

        conversation.addUserTurn("book a haircut", bookingIntent, partialSlots.asMap(), Confidence.of(0.8));

        // Mock slot filling engine
        when(slotFillingEngine.isSlotFillingComplete(eq(bookingIntent), any()))
            .thenReturn(false);

        // When
        boolean ready = orchestrator.isReadyToExecute(conversation);

        // Then
        assertThat(ready).isFalse();
    }
}
