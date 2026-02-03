package com.worksphere.secretary.conversation.domain.service;

import com.worksphere.secretary.conversation.domain.model.ConversationAction;
import com.worksphere.secretary.conversation.domain.model.ConversationState;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OrchestrationResultTest {

    @Test
    @DisplayName("Should create clarification result")
    void testClarificationFactory() {
        // Given
        ClarificationPrompt prompt = ClarificationPrompt.forMissingSlot(
            "customer_name",
            "May I have your name?",
            "continue_slot_filling"
        );

        // When
        OrchestrationResult result = OrchestrationResult.clarification(prompt);

        // Then
        assertThat(result.responseText()).isEqualTo("May I have your name?");
        assertThat(result.action()).isEqualTo(ConversationAction.REQUEST_CLARIFICATION);
        assertThat(result.suggestedState()).isNull();
        assertThat(result.requiresClarification()).isTrue();
        assertThat(result.clarificationPrompt()).isEqualTo(prompt);
    }

    @Test
    @DisplayName("Should create proceed result")
    void testProceedFactory() {
        // When
        OrchestrationResult result = OrchestrationResult.proceed(
            "Great! Let's continue.",
            ConversationAction.CONTINUE_SLOT_FILLING,
            ConversationState.SLOT_FILLING
        );

        // Then
        assertThat(result.responseText()).isEqualTo("Great! Let's continue.");
        assertThat(result.action()).isEqualTo(ConversationAction.CONTINUE_SLOT_FILLING);
        assertThat(result.suggestedState()).isEqualTo(ConversationState.SLOT_FILLING);
        assertThat(result.requiresClarification()).isFalse();
        assertThat(result.clarificationPrompt()).isNull();
    }

    @Test
    @DisplayName("Should create proceed result with null state")
    void testProceedFactory_NullState() {
        // When
        OrchestrationResult result = OrchestrationResult.proceed(
            "Hello!",
            ConversationAction.PROVIDE_INFORMATION,
            null
        );

        // Then
        assertThat(result.responseText()).isEqualTo("Hello!");
        assertThat(result.action()).isEqualTo(ConversationAction.PROVIDE_INFORMATION);
        assertThat(result.suggestedState()).isNull();
        assertThat(result.requiresClarification()).isFalse();
    }

    @Test
    @DisplayName("Should create escalate result")
    void testEscalateFactory() {
        // When
        OrchestrationResult result = OrchestrationResult.escalate("I'm having difficulty understanding.");

        // Then
        assertThat(result.responseText()).contains("Let me connect you with one of our team members");
        assertThat(result.responseText()).contains("I'm having difficulty understanding.");
        assertThat(result.action()).isEqualTo(ConversationAction.ESCALATE);
        assertThat(result.suggestedState()).isEqualTo(ConversationState.ESCALATION);
        assertThat(result.requiresClarification()).isFalse();
        assertThat(result.clarificationPrompt()).isNull();
    }

    @Test
    @DisplayName("Should create end conversation result")
    void testEndConversationFactory() {
        // When
        OrchestrationResult result = OrchestrationResult.endConversation("Thank you for calling!");

        // Then
        assertThat(result.responseText()).isEqualTo("Thank you for calling!");
        assertThat(result.action()).isEqualTo(ConversationAction.END_CONVERSATION);
        assertThat(result.suggestedState()).isEqualTo(ConversationState.GOODBYE);
        assertThat(result.requiresClarification()).isFalse();
        assertThat(result.clarificationPrompt()).isNull();
    }

    @Test
    @DisplayName("Should be a record with proper equality")
    void testRecordEquality() {
        // Given
        OrchestrationResult result1 = OrchestrationResult.proceed(
            "Text",
            ConversationAction.WAIT,
            null
        );
        OrchestrationResult result2 = OrchestrationResult.proceed(
            "Text",
            ConversationAction.WAIT,
            null
        );

        // Then
        assertThat(result1).isEqualTo(result2);
        assertThat(result1.hashCode()).isEqualTo(result2.hashCode());
    }
}
