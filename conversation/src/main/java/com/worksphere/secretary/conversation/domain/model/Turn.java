package com.worksphere.secretary.conversation.domain.model;

import com.worksphere.secretary.conversation.infrastructure.persistence.SlotMapConverter;
import jakarta.persistence.*;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;

/**
 * Entity representing a single turn in a conversation.
 * A turn is either a user utterance or an assistant response.
 */
@jakarta.persistence.Entity
@Table(name = "conversation_turns",
        uniqueConstraints = @UniqueConstraint(columnNames = {"conversation_id", "sequence_number"}),
        indexes = {
                @Index(name = "idx_turn_conversation", columnList = "conversation_id"),
                @Index(name = "idx_turn_tenant", columnList = "tenant_id"),
                @Index(name = "idx_turn_timestamp", columnList = "timestamp")
        })
public class Turn extends JpaEntity<UUID> {

    @Column(name = "conversation_id", nullable = false, insertable = false, updatable = false)
    private UUID conversationId;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "sequence_number", nullable = false)
    private int sequenceNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    private TurnRole role;

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @Embedded
    private Intent intent;

    @Column(name = "extracted_slots", columnDefinition = "jsonb")
    @Convert(converter = SlotMapConverter.class)
    private Map<String, String> extractedSlots;

    @Embedded
    private Confidence confidence;

    @Column(name = "timestamp", nullable = false)
    private LocalDateTime timestamp;

    protected Turn() {
        // Required by JPA
    }

    private Turn(
            UUID id,
            UUID conversationId,
            UUID tenantId,
            int sequenceNumber,
            TurnRole role,
            String content,
            Intent intent,
            Map<String, String> extractedSlots,
            Confidence confidence,
            LocalDateTime timestamp
    ) {
        super(id);
        this.conversationId = conversationId;
        this.tenantId = tenantId;
        this.sequenceNumber = sequenceNumber;
        this.role = role;
        this.content = content;
        this.intent = intent;
        this.extractedSlots = extractedSlots;
        this.confidence = confidence;
        this.timestamp = timestamp;
    }

    /**
     * Creates a user turn.
     *
     * @param conversationId the conversation ID
     * @param tenantId the tenant ID
     * @param sequenceNumber the turn sequence number
     * @param transcript the user's utterance
     * @param intent the detected intent
     * @param extractedSlots the extracted slots
     * @param confidence the intent confidence
     * @return a new user Turn
     */
    public static Turn user(
            UUID conversationId,
            UUID tenantId,
            int sequenceNumber,
            String transcript,
            Intent intent,
            Map<String, String> extractedSlots,
            Confidence confidence,
            Clock clock
    ) {
        return new Turn(
                UUID.randomUUID(),
                conversationId,
                tenantId,
                sequenceNumber,
                TurnRole.USER,
                transcript,
                intent,
                extractedSlots != null ? extractedSlots : Collections.emptyMap(),
                confidence,
                LocalDateTime.now(clock)
        );
    }

    /**
     * Creates an assistant turn.
     *
     * @param conversationId the conversation ID
     * @param tenantId the tenant ID
     * @param sequenceNumber the turn sequence number
     * @param response the assistant's response
     * @return a new assistant Turn
     */
    public static Turn assistant(
            UUID conversationId,
            UUID tenantId,
            int sequenceNumber,
            String response,
            Clock clock
    ) {
        return new Turn(
                UUID.randomUUID(),
                conversationId,
                tenantId,
                sequenceNumber,
                TurnRole.ASSISTANT,
                response,
                null,  // No intent for assistant turns
                Collections.emptyMap(),  // No slot extraction for assistant turns
                null,  // No confidence for assistant turns
                LocalDateTime.now(clock)
        );
    }

    // Getters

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

    public Intent getIntent() {
        return intent;
    }

    public Map<String, String> getExtractedSlots() {
        return extractedSlots != null ? extractedSlots : Collections.emptyMap();
    }

    public Confidence getConfidence() {
        return confidence;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    /**
     * @return true if this is a user turn
     */
    public boolean isUser() {
        return role == TurnRole.USER;
    }

    /**
     * @return true if this is an assistant turn
     */
    public boolean isAssistant() {
        return role == TurnRole.ASSISTANT;
    }

    /**
     * @return true if this turn has extracted slots
     */
    public boolean hasExtractedSlots() {
        return extractedSlots != null && !extractedSlots.isEmpty();
    }

    @Override
    public String toString() {
        return String.format("Turn{id=%s, seq=%d, role=%s, content='%s', intent=%s}",
                getId(), sequenceNumber, role,
                content != null ? content.substring(0, Math.min(50, content.length())) : "(null)",
                intent);
    }
}
