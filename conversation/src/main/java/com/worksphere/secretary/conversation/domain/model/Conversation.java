package com.worksphere.secretary.conversation.domain.model;

import com.worksphere.secretary.conversation.domain.event.ConversationEnded;
import com.worksphere.secretary.conversation.domain.event.ConversationStarted;
import com.worksphere.secretary.conversation.domain.event.StateTransitioned;
import com.worksphere.secretary.conversation.domain.event.TurnAdded;
import com.worksphere.secretary.domain.core.Result;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Aggregate root representing a conversation between the system and a caller.
 * Manages conversation state transitions and lifecycle.
 */
@Entity
@Table(name = "conversations")
public class Conversation extends JpaAggregateRoot<UUID> {

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @com.fasterxml.jackson.annotation.JsonProperty("callerId")
    @Column(name = "caller_id", nullable = false, length = 100)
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

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @JoinColumn(name = "conversation_id", nullable = false)
    @OrderBy("sequenceNumber ASC")
    private List<Turn> turns = new ArrayList<>();

    @Column(name = "accumulated_slots", columnDefinition = "jsonb")
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    private Map<String, String> accumulatedSlots = new HashMap<>();

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "type", column = @Column(name = "current_intent_type")),
            @AttributeOverride(name = "description", column = @Column(name = "current_intent_description"))
    })
    private Intent currentIntent;

    @Version
    private long version;

    @Transient
    private Clock clock = Clock.systemDefaultZone();

    protected Conversation() {
        super();
    }

    private Conversation(UUID id, UUID tenantId, CallerId callerId, Clock clock) {
        super(id);
        this.clock = clock;
        this.tenantId = tenantId;
        this.callerId = callerId.identifier();
        this.state = ConversationState.GREETING;
        this.createdAt = LocalDateTime.now(this.clock);
        this.updatedAt = this.createdAt;
        this.endedAt = null;
    }

    /**
     * Factory method to start a new conversation using the system default clock.
     *
     * @param tenantId the tenant identifier
     * @param callerId the caller's phone number
     * @return a new Conversation instance in GREETING state
     */
    public static Conversation start(UUID tenantId, CallerId callerId) {
        return start(tenantId, callerId, Clock.systemDefaultZone());
    }

    /**
     * Factory method to start a new conversation with an explicit clock.
     *
     * @param tenantId the tenant identifier
     * @param callerId the caller's phone number
     * @param clock the clock to use for timestamp generation
     * @return a new Conversation instance in GREETING state
     */
    public static Conversation start(UUID tenantId, CallerId callerId, Clock clock) {
        if (tenantId == null) {
            throw new IllegalArgumentException("Tenant ID cannot be null");
        }
        if (callerId == null) {
            throw new IllegalArgumentException("Caller ID cannot be null");
        }

        UUID conversationId = UUID.randomUUID();
        Conversation conversation = new Conversation(conversationId, tenantId, callerId, clock);
        conversation.registerEvent(new ConversationStarted(conversationId, tenantId, callerId.identifier()));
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
        this.updatedAt = LocalDateTime.now(this.clock);

        registerEvent(new StateTransitioned(this.getId(), oldState, newState));

        if (newState.isTerminal()) {
            this.endedAt = LocalDateTime.now(this.clock);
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

    @JsonIgnore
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

    @JsonIgnore
    public boolean isActive() {
        return !state.isTerminal() && endedAt == null;
    }

    /**
     * Adds a user turn to the conversation.
     *
     * @param transcript the user's utterance
     * @param intent the detected intent
     * @param extractedSlots the slots extracted from this turn
     * @param confidence the intent confidence
     * @return Result with this conversation if successful
     */
    public Result<Conversation> addUserTurn(
            String transcript,
            Intent intent,
            Map<String, String> extractedSlots,
            Confidence confidence
    ) {
        if (transcript == null || transcript.isBlank()) {
            return Result.failure("Transcript cannot be null or blank");
        }
        if (!isActive()) {
            return Result.failure("Cannot add turns to inactive conversation");
        }

        Turn turn = Turn.user(
                this.getId(),
                this.tenantId,
                turns.size(),
                transcript,
                intent,
                extractedSlots,
                confidence,
                this.clock
        );

        turns.add(turn);

        // Update current intent if provided
        if (intent != null) {
            this.currentIntent = intent;
        }

        // Merge extracted slots into accumulated slots
        if (extractedSlots != null && !extractedSlots.isEmpty()) {
            accumulatedSlots.putAll(extractedSlots);
        }

        this.updatedAt = LocalDateTime.now(this.clock);

        registerEvent(new TurnAdded(
                this.getId(),
                this.tenantId,
                turn.getSequenceNumber(),
                TurnRole.USER,
                transcript,
                turn.getTimestamp()
        ));

        return Result.success(this);
    }

    /**
     * Adds an assistant turn to the conversation.
     *
     * @param response the assistant's response
     * @return Result with this conversation if successful
     */
    public Result<Conversation> addAssistantTurn(String response) {
        if (response == null || response.isBlank()) {
            return Result.failure("Response cannot be null or blank");
        }
        if (!isActive()) {
            return Result.failure("Cannot add turns to inactive conversation");
        }

        Turn turn = Turn.assistant(
                this.getId(),
                this.tenantId,
                turns.size(),
                response,
                this.clock
        );

        turns.add(turn);
        this.updatedAt = LocalDateTime.now(this.clock);

        registerEvent(new TurnAdded(
                this.getId(),
                this.tenantId,
                turn.getSequenceNumber(),
                TurnRole.ASSISTANT,
                response,
                turn.getTimestamp()
        ));

        return Result.success(this);
    }

    /**
     * Gets the accumulated slots as a ConversationSlot value object.
     *
     * @return the accumulated slots
     */
    @JsonIgnore
    public ConversationSlot getAccumulatedSlots() {
        return ConversationSlot.of(new HashMap<>(accumulatedSlots));
    }

    /**
     * Gets the most recent N turns.
     *
     * @param count the number of recent turns to retrieve
     * @return list of recent turns (may be fewer than count if conversation is short)
     */
    public List<Turn> getRecentTurns(int count) {
        if (count <= 0) {
            return Collections.emptyList();
        }
        int start = Math.max(0, turns.size() - count);
        return new ArrayList<>(turns.subList(start, turns.size()));
    }

    /**
     * Gets the conversation context for LLM processing.
     *
     * @param recentTurnCount the number of recent turns to include
     * @return the conversation context
     */
    public ConversationContext getContext(int recentTurnCount) {
        return ConversationContext.of(
                getRecentTurns(recentTurnCount),
                getAccumulatedSlots(),
                currentIntent
        );
    }

    /**
     * Gets the current conversation intent.
     *
     * @return the current intent (may be null)
     */
    public Intent getCurrentIntent() {
        return currentIntent;
    }

    /**
     * Gets the total number of turns in this conversation.
     *
     * @return the turn count
     */
    @JsonIgnore
    public int getTurnCount() {
        return turns.size();
    }

    /**
     * Gets all turns in this conversation.
     *
     * @return immutable list of all turns
     */
    public List<Turn> getTurns() {
        return Collections.unmodifiableList(turns);
    }

    public long getVersion() {
        return version;
    }
}
