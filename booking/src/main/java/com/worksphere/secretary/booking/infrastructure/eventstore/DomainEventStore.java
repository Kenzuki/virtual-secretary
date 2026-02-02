package com.worksphere.secretary.booking.infrastructure.eventstore;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.worksphere.secretary.domain.core.DomainEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Service for storing domain events in the event store.
 * Provides audit trail and enables event sourcing capabilities.
 */
@Component
public class DomainEventStore {

    private static final Logger logger = LoggerFactory.getLogger(DomainEventStore.class);
    private final DomainEventStoreRepository repository;
    private final ObjectMapper objectMapper;

    public DomainEventStore(DomainEventStoreRepository repository) {
        this.repository = repository;
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
    }

    /**
     * Store a single domain event.
     */
    @Transactional
    public void store(DomainEvent event, String aggregateType, String aggregateId, String tenantId) {
        try {
            String eventData = objectMapper.writeValueAsString(event);
            StoredDomainEvent storedEvent = new StoredDomainEvent(
                    event.getEventId(),
                    tenantId,
                    aggregateType,
                    aggregateId,
                    event.getClass().getSimpleName(),
                    eventData,
                    event.getOccurredOn()
            );
            repository.save(storedEvent);
            logger.debug("Stored domain event: {} for aggregate {}:{}",
                    event.getClass().getSimpleName(), aggregateType, aggregateId);
        } catch (JsonProcessingException e) {
            logger.error("Failed to serialize domain event: {}", event.getClass().getSimpleName(), e);
            throw new RuntimeException("Failed to store domain event", e);
        }
    }

    /**
     * Store multiple domain events in a batch.
     */
    @Transactional
    public void storeAll(List<DomainEvent> events, String aggregateType, String aggregateId, String tenantId) {
        for (DomainEvent event : events) {
            store(event, aggregateType, aggregateId, tenantId);
        }
    }

    /**
     * Retrieve all events for a specific aggregate.
     * Useful for event sourcing and audit trails.
     */
    public List<StoredDomainEvent> getEventsForAggregate(String aggregateType, String aggregateId) {
        return repository.findByAggregateTypeAndAggregateIdOrderByOccurredOnAsc(aggregateType, aggregateId);
    }

    /**
     * Retrieve all events for a tenant.
     */
    public List<StoredDomainEvent> getEventsForTenant(String tenantId) {
        return repository.findByTenantIdOrderByOccurredOnDesc(tenantId);
    }
}
