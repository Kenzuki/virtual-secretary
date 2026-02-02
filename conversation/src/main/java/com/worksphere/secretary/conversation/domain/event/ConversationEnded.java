package com.worksphere.secretary.conversation.domain.event;

import com.worksphere.secretary.domain.core.DomainEvent;

import java.util.UUID;

/**
 * Domain event emitted when a conversation ends (transitions to GOODBYE state).
 */
public class ConversationEnded extends DomainEvent {
    private final UUID conversationId;
    private final UUID tenantId;

    public ConversationEnded(UUID conversationId, UUID tenantId) {
        super();
        this.conversationId = conversationId;
        this.tenantId = tenantId;
    }

    public UUID getConversationId() {
        return conversationId;
    }

    public UUID getTenantId() {
        return tenantId;
    }

    @Override
    public String toString() {
        return "ConversationEnded{" +
                "conversationId=" + conversationId +
                ", tenantId=" + tenantId +
                ", occurredOn=" + getOccurredOn() +
                '}';
    }
}
