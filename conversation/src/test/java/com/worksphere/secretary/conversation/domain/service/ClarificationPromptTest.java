package com.worksphere.secretary.conversation.domain.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ClarificationPromptTest {

    @Test
    @DisplayName("Should create clarification prompt for missing slot")
    void testForMissingSlot() {
        // When
        ClarificationPrompt prompt = ClarificationPrompt.forMissingSlot(
            "customer_name",
            "May I have your name?",
            "continue_slot_filling"
        );

        // Then
        assertThat(prompt.question()).isEqualTo("May I have your name?");
        assertThat(prompt.reason()).isEqualTo("missing_slot");
        assertThat(prompt.context()).isEqualTo("customer_name");
        assertThat(prompt.suggestedNext()).isEqualTo("continue_slot_filling");
    }

    @Test
    @DisplayName("Should create clarification prompt for invalid slot")
    void testForInvalidSlot() {
        // When
        ClarificationPrompt prompt = ClarificationPrompt.forInvalidSlot(
            "customer_phone",
            "abc123",
            "Please provide a valid phone number",
            "retry_slot"
        );

        // Then
        assertThat(prompt.question()).isEqualTo("Please provide a valid phone number");
        assertThat(prompt.reason()).isEqualTo("validation_error");
        assertThat(prompt.context()).isEqualTo("slot=customer_phone, value=abc123");
        assertThat(prompt.suggestedNext()).isEqualTo("retry_slot");
    }

    @Test
    @DisplayName("Should create clarification prompt for low confidence")
    void testForLowConfidence() {
        // When
        ClarificationPrompt prompt = ClarificationPrompt.forLowConfidence(
            "I'm not sure I understood. Could you clarify?",
            "clarify_intent"
        );

        // Then
        assertThat(prompt.question()).isEqualTo("I'm not sure I understood. Could you clarify?");
        assertThat(prompt.reason()).isEqualTo("low_confidence");
        assertThat(prompt.context()).isEqualTo("intent_unclear");
        assertThat(prompt.suggestedNext()).isEqualTo("clarify_intent");
    }

    @Test
    @DisplayName("Should be a record with proper equality")
    void testRecordEquality() {
        // Given
        ClarificationPrompt prompt1 = new ClarificationPrompt(
            "Question?",
            "reason",
            "context",
            "next"
        );
        ClarificationPrompt prompt2 = new ClarificationPrompt(
            "Question?",
            "reason",
            "context",
            "next"
        );

        // Then
        assertThat(prompt1).isEqualTo(prompt2);
        assertThat(prompt1.hashCode()).isEqualTo(prompt2.hashCode());
    }
}
