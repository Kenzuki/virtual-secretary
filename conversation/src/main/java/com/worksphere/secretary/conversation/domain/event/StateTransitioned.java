package com.worksphere.secretary.conversation.domain.event;

import com.worksphere.secretary.conversation.domain.model.ConversationState;
import com.worksphere.secretary.domain.core.DomainEvent;

import java.util.UUID;

/**
 * Domain event emitted when a conversation transitions between states.
 */
public class StateTransitioned extends DomainEvent {
    private final UUID conversationId;
    private final ConversationState fromState;
    private final ConversationState toState;

    public StateTransitioned(UUID conversationId, ConversationState fromState, ConversationState toState) {
        super();
        this.conversationId = conversationId;
        this.fromState = fromState;
        this.toState = toState;
    }

    public UUID getConversationId() {
        return conversationId;
    }

    public ConversationState getFromState() {
        return fromState;
    }

    public ConversationState getToState() {
        return toState;
    }

    @Override
    public String toString() {
        return "StateTransitioned{" +
                "conversationId=" + conversationId +
                ", fromState=" + fromState +
                ", toState=" + toState +
                ", occurredOn=" + getOccurredOn() +
                '}';
    }
}
