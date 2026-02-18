package com.worksphere.secretary.booking.infrastructure.eventstore;

import com.worksphere.secretary.booking.infrastructure.security.EncryptedStringConverter;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/**
 * Persistent representation of a domain event.
 * Stores events for audit trail and potential event sourcing.
 */
@Entity
@Table(name = "domain_events", indexes = {
        @Index(name = "idx_domain_events_tenant", columnList = "tenant_id"),
        @Index(name = "idx_domain_events_aggregate", columnList = "aggregate_type, aggregate_id"),
        @Index(name = "idx_domain_events_occurred_on", columnList = "occurred_on")
})
public class StoredDomainEvent {

    @Id
    @Column(name = "event_id")
    private UUID eventId;

    @Column(name = "tenant_id", nullable = false)
    private String tenantId;

    @Column(name = "aggregate_type", nullable = false)
    private String aggregateType;

    @Column(name = "aggregate_id", nullable = false)
    private String aggregateId;

    @Column(name = "event_type", nullable = false)
    private String eventType;

    @Column(name = "event_data", nullable = false, columnDefinition = "TEXT")
    @Convert(converter = EncryptedStringConverter.class)
    private String eventData;

    @Column(name = "occurred_on", nullable = false)
    private Instant occurredOn;

    @Column(name = "stored_on", nullable = false)
    private Instant storedOn;

    protected StoredDomainEvent() {
        // For JPA
    }

    public StoredDomainEvent(
            UUID eventId,
            String tenantId,
            String aggregateType,
            String aggregateId,
            String eventType,
            String eventData,
            Instant occurredOn) {
        this.eventId = eventId;
        this.tenantId = tenantId;
        this.aggregateType = aggregateType;
        this.aggregateId = aggregateId;
        this.eventType = eventType;
        this.eventData = eventData;
        this.occurredOn = occurredOn;
        this.storedOn = Instant.now();
    }

    public UUID getEventId() {
        return eventId;
    }

    public String getTenantId() {
        return tenantId;
    }

    public String getAggregateType() {
        return aggregateType;
    }

    public String getAggregateId() {
        return aggregateId;
    }

    public String getEventType() {
        return eventType;
    }

    public String getEventData() {
        return eventData;
    }

    public Instant getOccurredOn() {
        return occurredOn;
    }

    public Instant getStoredOn() {
        return storedOn;
    }
}
