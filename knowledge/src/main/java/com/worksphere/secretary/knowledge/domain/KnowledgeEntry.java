package com.worksphere.secretary.knowledge.domain;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.AggregateRoot;
import com.worksphere.secretary.domain.exception.ValidationException;
import jakarta.persistence.*;
import org.hibernate.annotations.Array;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

/**
 * Aggregate Root for Knowledge Entry.
 * Represents a piece of knowledge (FAQ, documentation) with semantic search capability.
 */
@Entity
@Table(
    name = "knowledge_entries",
    indexes = {
        @Index(name = "idx_knowledge_tenant_category", columnList = "tenant_id, category"),
        @Index(name = "idx_knowledge_tenant_active", columnList = "tenant_id, is_active")
    }
)
public class KnowledgeEntry extends AggregateRoot<UUID> {

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "question", nullable = false, columnDefinition = "TEXT")
    private String question;

    @Column(name = "answer", nullable = false, columnDefinition = "TEXT")
    private String answer;

    @Column(name = "category", nullable = false, length = 100)
    private String category;

    /**
     * Vector embedding for semantic search.
     * Stored as pgvector type in PostgreSQL.
     */
    @Column(name = "embedding")
    @JdbcTypeCode(SqlTypes.VECTOR)
    @Array(length = 1536)
    private float[] embeddingVector;

    /**
     * Name of the model that generated the embedding.
     * Examples: "text-embedding-3-small", "mxbai-embed-large"
     */
    @Column(name = "embedding_model", length = 100)
    private String embeddingModel;

    /**
     * Dimensions of the embedding vector.
     * Tracks the actual vector size for mixed embeddings.
     */
    @Column(name = "embedding_dimensions")
    private Integer embeddingDimensions;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "metadata", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private String metadata;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected KnowledgeEntry() {
        super();
    }

    public KnowledgeEntry(
        TenantId tenantId,
        String question,
        String answer,
        KnowledgeCategory category
    ) {
        super(UUID.randomUUID());
        validateQuestion(question);
        validateAnswer(answer);

        this.tenantId = tenantId.value();
        this.question = question.trim();
        this.answer = answer.trim();
        this.category = category.value();
        this.isActive = true;
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    // Business logic

    public void updateQuestion(String newQuestion) {
        validateQuestion(newQuestion);
        this.question = newQuestion.trim();
        this.updatedAt = Instant.now();
        // Note: Embedding should be regenerated after question update
    }

    public void updateAnswer(String newAnswer) {
        validateAnswer(newAnswer);
        this.answer = newAnswer.trim();
        this.updatedAt = Instant.now();
    }

    public void updateCategory(KnowledgeCategory newCategory) {
        this.category = newCategory.value();
        this.updatedAt = Instant.now();
    }

    public void setEmbedding(Embedding embedding) {
        this.embeddingVector = embedding.toArray();
        this.updatedAt = Instant.now();
    }

    public void setEmbedding(Embedding embedding, String modelName) {
        this.embeddingVector = embedding.toArray();
        this.embeddingModel = modelName;
        this.embeddingDimensions = embedding.getDimensions();
        this.updatedAt = Instant.now();
    }

    public void activate() {
        this.isActive = true;
        this.updatedAt = Instant.now();
    }

    public void deactivate() {
        this.isActive = false;
        this.updatedAt = Instant.now();
    }

    public void setMetadata(String metadata) {
        this.metadata = metadata;
        this.updatedAt = Instant.now();
    }

    /**
     * Calculates semantic similarity with another knowledge entry.
     */
    public double calculateSimilarity(KnowledgeEntry other) {
        if (this.embeddingVector == null || other.embeddingVector == null) {
            throw new IllegalStateException("Cannot calculate similarity without embeddings");
        }
        Embedding thisEmbedding = Embedding.ofUnsafe(this.embeddingVector);
        Embedding otherEmbedding = Embedding.ofUnsafe(other.embeddingVector);
        return thisEmbedding.cosineSimilarity(otherEmbedding);
    }

    // Validation

    private void validateQuestion(String question) {
        if (question == null || question.isBlank()) {
            throw new ValidationException("Question cannot be null or blank");
        }
        if (question.length() < 5) {
            throw new ValidationException("Question must be at least 5 characters long");
        }
        if (question.length() > 1000) {
            throw new ValidationException("Question cannot exceed 1000 characters");
        }
    }

    private void validateAnswer(String answer) {
        if (answer == null || answer.isBlank()) {
            throw new ValidationException("Answer cannot be null or blank");
        }
        if (answer.length() < 5) {
            throw new ValidationException("Answer must be at least 5 characters long");
        }
        if (answer.length() > 5000) {
            throw new ValidationException("Answer cannot exceed 5000 characters");
        }
    }

    // JPA lifecycle

    @PrePersist
    protected void onCreate() {
        if (id == null) {
            id = UUID.randomUUID();
        }
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        if (updatedAt == null) {
            updatedAt = Instant.now();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    // Getters

    public TenantId getTenantId() {
        return TenantId.of(tenantId);
    }

    public String getQuestion() {
        return question;
    }

    public String getAnswer() {
        return answer;
    }

    public KnowledgeCategory getCategory() {
        return KnowledgeCategory.of(category);
    }

    public Embedding getEmbedding() {
        return embeddingVector != null ? Embedding.ofUnsafe(embeddingVector) : null;
    }

    public boolean isActive() {
        return isActive;
    }

    public String getMetadata() {
        return metadata;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public boolean hasEmbedding() {
        return embeddingVector != null && embeddingVector.length > 0;
    }

    public String getEmbeddingModel() {
        return embeddingModel;
    }

    public Integer getEmbeddingDimensions() {
        return embeddingDimensions;
    }
}