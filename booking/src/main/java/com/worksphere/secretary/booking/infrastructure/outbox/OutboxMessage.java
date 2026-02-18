package com.worksphere.secretary.booking.infrastructure.outbox;

import com.worksphere.secretary.booking.infrastructure.security.EncryptedStringConverter;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/**
 * Outbox pattern implementation for reliable webhook delivery.
 * Messages are first stored in the database and then processed asynchronously.
 */
@Entity
@Table(name = "outbox_messages", indexes = {
        @Index(name = "idx_outbox_status", columnList = "status"),
        @Index(name = "idx_outbox_tenant", columnList = "tenant_id"),
        @Index(name = "idx_outbox_scheduled", columnList = "scheduled_at")
})
public class OutboxMessage {

    @Id
    @Column(name = "message_id")
    private UUID messageId;

    @Column(name = "tenant_id", nullable = false)
    private String tenantId;

    @Column(name = "event_type", nullable = false)
    private String eventType;

    @Column(name = "aggregate_type", nullable = false)
    private String aggregateType;

    @Column(name = "aggregate_id", nullable = false)
    private String aggregateId;

    @Column(name = "payload", nullable = false, columnDefinition = "TEXT")
    @Convert(converter = EncryptedStringConverter.class)
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private OutboxStatus status;

    @Column(name = "retry_count", nullable = false)
    private int retryCount;

    @Column(name = "max_retries", nullable = false)
    private int maxRetries;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "scheduled_at", nullable = false)
    private Instant scheduledAt;

    @Column(name = "processed_at")
    private Instant processedAt;

    @Column(name = "last_error", length = 1000)
    private String lastError;

    protected OutboxMessage() {
        // For JPA
    }

    private OutboxMessage(
            UUID messageId,
            String tenantId,
            String eventType,
            String aggregateType,
            String aggregateId,
            String payload,
            int maxRetries) {
        this.messageId = messageId;
        this.tenantId = tenantId;
        this.eventType = eventType;
        this.aggregateType = aggregateType;
        this.aggregateId = aggregateId;
        this.payload = payload;
        this.status = OutboxStatus.PENDING;
        this.retryCount = 0;
        this.maxRetries = maxRetries;
        this.createdAt = Instant.now();
        this.scheduledAt = Instant.now();
    }

    public static OutboxMessage create(
            String tenantId,
            String eventType,
            String aggregateType,
            String aggregateId,
            String payload) {
        return new OutboxMessage(
                UUID.randomUUID(),
                tenantId,
                eventType,
                aggregateType,
                aggregateId,
                payload,
                5 // Default max retries
        );
    }

    public void markAsProcessing() {
        this.status = OutboxStatus.PROCESSING;
    }

    public void markAsProcessed() {
        this.status = OutboxStatus.PROCESSED;
        this.processedAt = Instant.now();
    }

    public void markAsFailed(String error) {
        this.retryCount++;
        this.lastError = error;

        if (this.retryCount >= this.maxRetries) {
            this.status = OutboxStatus.FAILED;
        } else {
            this.status = OutboxStatus.PENDING;
            // Exponential backoff: 2^retryCount minutes
            this.scheduledAt = Instant.now().plusSeconds((long) Math.pow(2, retryCount) * 60);
        }
    }

    public boolean canBeRetried() {
        return status == OutboxStatus.PENDING && Instant.now().isAfter(scheduledAt);
    }

    // Getters
    public UUID getMessageId() {
        return messageId;
    }

    public String getTenantId() {
        return tenantId;
    }

    public String getEventType() {
        return eventType;
    }

    public String getAggregateType() {
        return aggregateType;
    }

    public String getAggregateId() {
        return aggregateId;
    }

    public String getPayload() {
        return payload;
    }

    public OutboxStatus getStatus() {
        return status;
    }

    public int getRetryCount() {
        return retryCount;
    }

    public int getMaxRetries() {
        return maxRetries;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getScheduledAt() {
        return scheduledAt;
    }

    public Instant getProcessedAt() {
        return processedAt;
    }

    public String getLastError() {
        return lastError;
    }
}
