package com.worksphere.secretary.conversation.domain.model;

import com.worksphere.secretary.conversation.domain.event.ConversationEnded;
import com.worksphere.secretary.conversation.domain.event.ConversationStarted;
import com.worksphere.secretary.conversation.domain.event.StateTransitioned;
import com.worksphere.secretary.domain.core.AggregateRoot;
import com.worksphere.secretary.domain.core.Result;
import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Aggregate root representing a conversation between the system and a caller.
 * Manages conversation state transitions and lifecycle.
 */
@Entity
@Table(name = "conversations")
public class Conversation extends AggregateRoot<UUID> {

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "caller_id", nullable = false, length = 20)
    private String callerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "state", nullable = false, length = 50)
    private ConversationState state;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "ended_at")
    private LocalDateTime endedAt;

    protected Conversation() {
        super();
    }

    private Conversation(UUID id, UUID tenantId, CallerId callerId) {
        super(id);
        this.tenantId = tenantId;
        this.callerId = callerId.phoneNumber();
        this.state = ConversationState.GREETING;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = this.createdAt;
        this.endedAt = null;
    }

    /**
     * Factory method to start a new conversation.
     *
     * @param tenantId the tenant identifier
     * @param callerId the caller's phone number
     * @return a new Conversation instance in GREETING state
     */
    public static Conversation start(UUID tenantId, CallerId callerId) {
        if (tenantId == null) {
            throw new IllegalArgumentException("Tenant ID cannot be null");
        }
        if (callerId == null) {
            throw new IllegalArgumentException("Caller ID cannot be null");
        }

        UUID conversationId = UUID.randomUUID();
        Conversation conversation = new Conversation(conversationId, tenantId, callerId);
        conversation.registerEvent(new ConversationStarted(conversationId, tenantId, callerId.phoneNumber()));
        return conversation;
    }

    /**
     * Transitions the conversation to a new state.
     * Validates that the transition is allowed by the state machine.
     *
     * @param newState the target state
     * @return Result with this conversation if successful, or error message if transition is invalid
     */
    public Result<Conversation> transitionTo(ConversationState newState) {
        if (newState == null) {
            return Result.failure("Target state cannot be null");
        }

        if (state.isTerminal()) {
            return Result.failure("Cannot transition from terminal state " + state);
        }

        if (!state.canTransitionTo(newState)) {
            return Result.failure("Invalid transition from " + state + " to " + newState);
        }

        ConversationState oldState = this.state;
        this.state = newState;
        this.updatedAt = LocalDateTime.now();

        registerEvent(new StateTransitioned(this.getId(), oldState, newState));

        if (newState.isTerminal()) {
            this.endedAt = LocalDateTime.now();
            registerEvent(new ConversationEnded(this.getId(), this.tenantId));
        }

        return Result.success(this);
    }

    /**
     * Ends the conversation by transitioning to GOODBYE state.
     * Shortcut method for transitionTo(GOODBYE).
     *
     * @return Result with this conversation if successful, or error message if transition is invalid
     */
    public Result<Conversation> end() {
        return transitionTo(ConversationState.GOODBYE);
    }

    // Getters
    public UUID getTenantId() {
        return tenantId;
    }

    public CallerId getCallerId() {
        return CallerId.of(callerId);
    }

    public ConversationState getState() {
        return state;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public LocalDateTime getEndedAt() {
        return endedAt;
    }

    public boolean isActive() {
        return !state.isTerminal() && endedAt == null;
    }
}
