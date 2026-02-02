package com.worksphere.secretary.conversation.domain.model;

import com.worksphere.secretary.conversation.domain.event.ConversationEnded;
import com.worksphere.secretary.conversation.domain.event.StateTransitioned;
import com.worksphere.secretary.domain.core.DomainEvent;
import com.worksphere.secretary.domain.core.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ConversationTest {

    private UUID tenantId;
    private CallerId callerId;

    @BeforeEach
    void setUp() {
        tenantId = UUID.randomUUID();
        callerId = CallerId.of("+48123456789");
    }

    @Test
    void shouldStartConversationInGreetingState() {
        Conversation conversation = Conversation.start(tenantId, callerId);

        assertThat(conversation).isNotNull();
        assertThat(conversation.getId()).isNotNull();
        assertThat(conversation.getTenantId()).isEqualTo(tenantId);
        assertThat(conversation.getCallerId()).isEqualTo(callerId);
        assertThat(conversation.getState()).isEqualTo(ConversationState.GREETING);
        assertThat(conversation.getCreatedAt()).isNotNull();
        assertThat(conversation.getUpdatedAt()).isNotNull();
        assertThat(conversation.getEndedAt()).isNull();
        assertThat(conversation.isActive()).isTrue();
    }

    @Test
    void shouldRegisterConversationStartedEvent() {
        Conversation conversation = Conversation.start(tenantId, callerId);

        List<DomainEvent> events = conversation.getDomainEvents();
        assertThat(events).hasSize(1);
        assertThat(events.getFirst()).isInstanceOf(com.worksphere.secretary.conversation.domain.event.ConversationStarted.class);
    }

    @Test
    void shouldRejectNullTenantId() {
        assertThatThrownBy(() -> Conversation.start(null, callerId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Tenant ID cannot be null");
    }

    @Test
    void shouldRejectNullCallerId() {
        assertThatThrownBy(() -> Conversation.start(tenantId, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Caller ID cannot be null");
    }

    @Test
    void shouldTransitionToValidState() {
        Conversation conversation = Conversation.start(tenantId, callerId);
        conversation.clearDomainEvents();

        Result<Conversation> result = conversation.transitionTo(ConversationState.INFO_QUERY);

        assertThat(result.isSuccess()).isTrue();
        assertThat(conversation.getState()).isEqualTo(ConversationState.INFO_QUERY);
        assertThat(conversation.getUpdatedAt()).isNotNull();
        assertThat(conversation.getEndedAt()).isNull();
    }

    @Test
    void shouldRegisterStateTransitionedEvent() {
        Conversation conversation = Conversation.start(tenantId, callerId);
        conversation.clearDomainEvents();

        conversation.transitionTo(ConversationState.INFO_QUERY);

        List<DomainEvent> events = conversation.getDomainEvents();
        assertThat(events).hasSize(1);
        assertThat(events.getFirst()).isInstanceOf(StateTransitioned.class);
    }

    @Test
    void shouldRejectInvalidTransition() {
        Conversation conversation = Conversation.start(tenantId, callerId);

        Result<Conversation> result = conversation.transitionTo(ConversationState.CONFIRMATION);

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent();
        assertThat(result.getError().get()).contains("Invalid transition");
        assertThat(conversation.getState()).isEqualTo(ConversationState.GREETING);
    }

    @Test
    void shouldRejectTransitionFromTerminalState() {
        Conversation conversation = Conversation.start(tenantId, callerId);
        conversation.transitionTo(ConversationState.GOODBYE);
        conversation.clearDomainEvents();

        Result<Conversation> result = conversation.transitionTo(ConversationState.GREETING);

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent();
        assertThat(result.getError().get()).contains("Cannot transition from terminal state");
        assertThat(conversation.getState()).isEqualTo(ConversationState.GOODBYE);
    }

    @Test
    void shouldRejectNullTargetState() {
        Conversation conversation = Conversation.start(tenantId, callerId);

        Result<Conversation> result = conversation.transitionTo(null);

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent();
        assertThat(result.getError().get()).contains("Target state cannot be null");
    }

    @Test
    void shouldSetEndedAtWhenTransitioningToGoodbye() {
        Conversation conversation = Conversation.start(tenantId, callerId);

        Result<Conversation> result = conversation.transitionTo(ConversationState.GOODBYE);

        assertThat(result.isSuccess()).isTrue();
        assertThat(conversation.getState()).isEqualTo(ConversationState.GOODBYE);
        assertThat(conversation.getEndedAt()).isNotNull();
        assertThat(conversation.isActive()).isFalse();
    }

    @Test
    void shouldRegisterConversationEndedEventWhenTransitioningToGoodbye() {
        Conversation conversation = Conversation.start(tenantId, callerId);
        conversation.clearDomainEvents();

        conversation.transitionTo(ConversationState.GOODBYE);

        List<DomainEvent> events = conversation.getDomainEvents();
        assertThat(events).hasSize(2); // StateTransitioned + ConversationEnded
        assertThat(events.get(0)).isInstanceOf(StateTransitioned.class);
        assertThat(events.get(1)).isInstanceOf(ConversationEnded.class);
    }

    @Test
    void shouldEndConversationUsingShortcutMethod() {
        Conversation conversation = Conversation.start(tenantId, callerId);

        Result<Conversation> result = conversation.end();

        assertThat(result.isSuccess()).isTrue();
        assertThat(conversation.getState()).isEqualTo(ConversationState.GOODBYE);
        assertThat(conversation.getEndedAt()).isNotNull();
        assertThat(conversation.isActive()).isFalse();
    }

    @Test
    void shouldFollowCompleteConversationLifecycle() {
        Conversation conversation = Conversation.start(tenantId, callerId);
        assertThat(conversation.getState()).isEqualTo(ConversationState.GREETING);

        conversation.transitionTo(ConversationState.INFO_QUERY);
        assertThat(conversation.getState()).isEqualTo(ConversationState.INFO_QUERY);

        conversation.transitionTo(ConversationState.SLOT_FILLING);
        assertThat(conversation.getState()).isEqualTo(ConversationState.SLOT_FILLING);

        conversation.transitionTo(ConversationState.CONFIRMATION);
        assertThat(conversation.getState()).isEqualTo(ConversationState.CONFIRMATION);

        Result<Conversation> result = conversation.end();
        assertThat(result.isSuccess()).isTrue();
        assertThat(conversation.getState()).isEqualTo(ConversationState.GOODBYE);
        assertThat(conversation.isActive()).isFalse();
    }

    @Test
    void shouldAllowTransitionBackToSlotFillingFromConfirmation() {
        Conversation conversation = Conversation.start(tenantId, callerId);
        conversation.transitionTo(ConversationState.SLOT_FILLING);
        conversation.transitionTo(ConversationState.CONFIRMATION);

        Result<Conversation> result = conversation.transitionTo(ConversationState.SLOT_FILLING);

        assertThat(result.isSuccess()).isTrue();
        assertThat(conversation.getState()).isEqualTo(ConversationState.SLOT_FILLING);
    }

    @Test
    void shouldAllowEscalationFromAnyState() {
        Conversation conversation = Conversation.start(tenantId, callerId);

        Result<Conversation> result = conversation.transitionTo(ConversationState.ESCALATION);
        assertThat(result.isSuccess()).isTrue();
        assertThat(conversation.getState()).isEqualTo(ConversationState.ESCALATION);

        // From escalation, only GOODBYE is allowed
        Result<Conversation> endResult = conversation.end();
        assertThat(endResult.isSuccess()).isTrue();
        assertThat(conversation.getState()).isEqualTo(ConversationState.GOODBYE);
    }
}
