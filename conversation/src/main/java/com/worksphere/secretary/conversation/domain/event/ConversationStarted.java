package com.worksphere.secretary.conversation.domain.event;

import com.worksphere.secretary.domain.core.DomainEvent;
import com.worksphere.secretary.conversation.infrastructure.logging.LogMasker;

import java.util.UUID;

/**
 * Domain event emitted when a new conversation is started.
 */
public class ConversationStarted extends DomainEvent {
    private final UUID conversationId;
    private final UUID tenantId;
    private final String callerId;

    public ConversationStarted(UUID conversationId, UUID tenantId, String callerId) {
        super();
        this.conversationId = conversationId;
        this.tenantId = tenantId;
        this.callerId = callerId;
    }

    public UUID getConversationId() {
        return conversationId;
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public String getCallerId() {
        return callerId;
    }

    @Override
    public String toString() {
        return "ConversationStarted{" +
                "conversationId=" + conversationId +
                ", tenantId=" + tenantId +
                ", callerId='" + LogMasker.maskPhoneNumber(callerId) + '\'' +
                ", occurredOn=" + getOccurredOn() +
                '}';
    }
}
