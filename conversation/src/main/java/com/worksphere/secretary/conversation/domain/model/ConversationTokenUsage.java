package com.worksphere.secretary.conversation.domain.model;

import com.worksphere.secretary.conversation.infrastructure.nlu.claude.TokenUsage;
import com.worksphere.secretary.domain.common.TenantId;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/**
 * Entity representing token usage for a Claude API call.
 * Used for billing, analytics, and monitoring token consumption.
 */
@Entity
@Table(name = "conversation_token_usage")
public class ConversationTokenUsage {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "conversation_id")
    private UUID conversationId;

    @Column(name = "prompt_tokens", nullable = false)
    private int promptTokens;

    @Column(name = "completion_tokens", nullable = false)
    private int completionTokens;

    @Column(name = "total_tokens", nullable = false)
    private int totalTokens;

    @Column(name = "model_name", nullable = false, length = 100)
    private String modelName;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    // JPA requires default constructor
    protected ConversationTokenUsage() {
    }

    private ConversationTokenUsage(
            UUID tenantId,
            UUID conversationId,
            int promptTokens,
            int completionTokens,
            int totalTokens,
            String modelName,
            Instant createdAt
    ) {
        this.tenantId = tenantId;
        this.conversationId = conversationId;
        this.promptTokens = promptTokens;
        this.completionTokens = completionTokens;
        this.totalTokens = totalTokens;
        this.modelName = modelName;
        this.createdAt = createdAt;
    }

    /**
     * Factory method to create a new ConversationTokenUsage record.
     *
     * @param tenantId       The tenant ID
     * @param conversationId The conversation ID (may be null for non-conversational calls)
     * @param usage          The token usage information
     * @param modelName      The Claude model name
     * @return A new ConversationTokenUsage instance
     */
    public static ConversationTokenUsage create(
            TenantId tenantId,
            ConversationId conversationId,
            TokenUsage usage,
            String modelName
    ) {
        return new ConversationTokenUsage(
                tenantId.value(),
                conversationId != null ? conversationId.value() : null,
                usage.promptTokens(),
                usage.completionTokens(),
                usage.totalTokens(),
                modelName,
                Instant.now()
        );
    }

    // Getters
    public UUID getId() {
        return id;
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public UUID getConversationId() {
        return conversationId;
    }

    public int getPromptTokens() {
        return promptTokens;
    }

    public int getCompletionTokens() {
        return completionTokens;
    }

    public int getTotalTokens() {
        return totalTokens;
    }

    public String getModelName() {
        return modelName;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
