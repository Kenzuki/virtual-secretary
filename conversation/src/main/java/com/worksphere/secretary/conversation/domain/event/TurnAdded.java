package com.worksphere.secretary.conversation.domain.event;

import com.worksphere.secretary.conversation.domain.model.TurnRole;
import com.worksphere.secretary.domain.core.DomainEvent;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Domain event indicating a turn was added to a conversation.
 */
public class TurnAdded extends DomainEvent {

    private final UUID conversationId;
    private final UUID tenantId;
    private final int sequenceNumber;
    private final TurnRole role;
    private final String content;
    private final LocalDateTime timestamp;

    public TurnAdded(
            UUID conversationId,
            UUID tenantId,
            int sequenceNumber,
            TurnRole role,
            String content,
            LocalDateTime timestamp
    ) {
        super();
        this.conversationId = conversationId;
        this.tenantId = tenantId;
        this.sequenceNumber = sequenceNumber;
        this.role = role;
        this.content = content;
        this.timestamp = timestamp;
    }

    public UUID getConversationId() {
        return conversationId;
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public int getSequenceNumber() {
        return sequenceNumber;
    }

    public TurnRole getRole() {
        return role;
    }

    public String getContent() {
        return content;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    @Override
    public String toString() {
        return "TurnAdded{" +
                "conversationId=" + conversationId +
                ", sequenceNumber=" + sequenceNumber +
                ", role=" + role +
                ", occurredOn=" + getOccurredOn() +
                '}';
    }
}
