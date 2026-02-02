package com.worksphere.secretary.conversation.domain.model;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ConversationStateTest {

    @Test
    void shouldAllowValidTransitionsFromGreeting() {
        assertThat(ConversationState.GREETING.canTransitionTo(ConversationState.INFO_QUERY)).isTrue();
        assertThat(ConversationState.GREETING.canTransitionTo(ConversationState.SLOT_FILLING)).isTrue();
        assertThat(ConversationState.GREETING.canTransitionTo(ConversationState.ESCALATION)).isTrue();
        assertThat(ConversationState.GREETING.canTransitionTo(ConversationState.GOODBYE)).isTrue();
    }

    @Test
    void shouldRejectInvalidTransitionsFromGreeting() {
        assertThat(ConversationState.GREETING.canTransitionTo(ConversationState.CONFIRMATION)).isFalse();
        assertThat(ConversationState.GREETING.canTransitionTo(ConversationState.GREETING)).isFalse();
    }

    @Test
    void shouldAllowValidTransitionsFromInfoQuery() {
        assertThat(ConversationState.INFO_QUERY.canTransitionTo(ConversationState.INFO_QUERY)).isTrue();
        assertThat(ConversationState.INFO_QUERY.canTransitionTo(ConversationState.SLOT_FILLING)).isTrue();
        assertThat(ConversationState.INFO_QUERY.canTransitionTo(ConversationState.ESCALATION)).isTrue();
        assertThat(ConversationState.INFO_QUERY.canTransitionTo(ConversationState.GOODBYE)).isTrue();
    }

    @Test
    void shouldRejectInvalidTransitionsFromInfoQuery() {
        assertThat(ConversationState.INFO_QUERY.canTransitionTo(ConversationState.GREETING)).isFalse();
        assertThat(ConversationState.INFO_QUERY.canTransitionTo(ConversationState.CONFIRMATION)).isFalse();
    }

    @Test
    void shouldAllowValidTransitionsFromSlotFilling() {
        assertThat(ConversationState.SLOT_FILLING.canTransitionTo(ConversationState.SLOT_FILLING)).isTrue();
        assertThat(ConversationState.SLOT_FILLING.canTransitionTo(ConversationState.CONFIRMATION)).isTrue();
        assertThat(ConversationState.SLOT_FILLING.canTransitionTo(ConversationState.ESCALATION)).isTrue();
        assertThat(ConversationState.SLOT_FILLING.canTransitionTo(ConversationState.GOODBYE)).isTrue();
    }

    @Test
    void shouldRejectInvalidTransitionsFromSlotFilling() {
        assertThat(ConversationState.SLOT_FILLING.canTransitionTo(ConversationState.GREETING)).isFalse();
        assertThat(ConversationState.SLOT_FILLING.canTransitionTo(ConversationState.INFO_QUERY)).isFalse();
    }

    @Test
    void shouldAllowValidTransitionsFromConfirmation() {
        assertThat(ConversationState.CONFIRMATION.canTransitionTo(ConversationState.SLOT_FILLING)).isTrue();
        assertThat(ConversationState.CONFIRMATION.canTransitionTo(ConversationState.GOODBYE)).isTrue();
        assertThat(ConversationState.CONFIRMATION.canTransitionTo(ConversationState.ESCALATION)).isTrue();
    }

    @Test
    void shouldRejectInvalidTransitionsFromConfirmation() {
        assertThat(ConversationState.CONFIRMATION.canTransitionTo(ConversationState.GREETING)).isFalse();
        assertThat(ConversationState.CONFIRMATION.canTransitionTo(ConversationState.INFO_QUERY)).isFalse();
        assertThat(ConversationState.CONFIRMATION.canTransitionTo(ConversationState.CONFIRMATION)).isFalse();
    }

    @Test
    void shouldAllowOnlyGoodbyeFromEscalation() {
        assertThat(ConversationState.ESCALATION.canTransitionTo(ConversationState.GOODBYE)).isTrue();
    }

    @Test
    void shouldRejectAllTransitionsExceptGoodbyeFromEscalation() {
        assertThat(ConversationState.ESCALATION.canTransitionTo(ConversationState.GREETING)).isFalse();
        assertThat(ConversationState.ESCALATION.canTransitionTo(ConversationState.INFO_QUERY)).isFalse();
        assertThat(ConversationState.ESCALATION.canTransitionTo(ConversationState.SLOT_FILLING)).isFalse();
        assertThat(ConversationState.ESCALATION.canTransitionTo(ConversationState.CONFIRMATION)).isFalse();
        assertThat(ConversationState.ESCALATION.canTransitionTo(ConversationState.ESCALATION)).isFalse();
    }

    @Test
    void shouldRejectAllTransitionsFromGoodbye() {
        assertThat(ConversationState.GOODBYE.canTransitionTo(ConversationState.GREETING)).isFalse();
        assertThat(ConversationState.GOODBYE.canTransitionTo(ConversationState.INFO_QUERY)).isFalse();
        assertThat(ConversationState.GOODBYE.canTransitionTo(ConversationState.SLOT_FILLING)).isFalse();
        assertThat(ConversationState.GOODBYE.canTransitionTo(ConversationState.CONFIRMATION)).isFalse();
        assertThat(ConversationState.GOODBYE.canTransitionTo(ConversationState.ESCALATION)).isFalse();
        assertThat(ConversationState.GOODBYE.canTransitionTo(ConversationState.GOODBYE)).isFalse();
    }

    @Test
    void shouldReturnCorrectAllowedTransitions() {
        Set<ConversationState> greetingTransitions = ConversationState.GREETING.getAllowedTransitions();
        assertThat(greetingTransitions).containsExactlyInAnyOrder(
                ConversationState.INFO_QUERY,
                ConversationState.SLOT_FILLING,
                ConversationState.ESCALATION,
                ConversationState.GOODBYE
        );
    }

    @Test
    void shouldIdentifyTerminalState() {
        assertThat(ConversationState.GOODBYE.isTerminal()).isTrue();
        assertThat(ConversationState.GREETING.isTerminal()).isFalse();
        assertThat(ConversationState.INFO_QUERY.isTerminal()).isFalse();
        assertThat(ConversationState.SLOT_FILLING.isTerminal()).isFalse();
        assertThat(ConversationState.CONFIRMATION.isTerminal()).isFalse();
        assertThat(ConversationState.ESCALATION.isTerminal()).isFalse();
    }

    @Test
    void shouldIdentifyStatesRequiringUserInput() {
        assertThat(ConversationState.GREETING.requiresUserInput()).isTrue();
        assertThat(ConversationState.INFO_QUERY.requiresUserInput()).isTrue();
        assertThat(ConversationState.SLOT_FILLING.requiresUserInput()).isTrue();
        assertThat(ConversationState.CONFIRMATION.requiresUserInput()).isTrue();
        assertThat(ConversationState.ESCALATION.requiresUserInput()).isTrue();
        assertThat(ConversationState.GOODBYE.requiresUserInput()).isFalse();
    }
}
