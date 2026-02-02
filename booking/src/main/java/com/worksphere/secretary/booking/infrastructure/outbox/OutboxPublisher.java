package com.worksphere.secretary.booking.infrastructure.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.worksphere.secretary.domain.core.DomainEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Publishes domain events to the outbox for reliable webhook delivery.
 */
@Component
public class OutboxPublisher {

    private static final Logger logger = LoggerFactory.getLogger(OutboxPublisher.class);
    private final OutboxMessageRepository repository;
    private final ObjectMapper objectMapper;

    public OutboxPublisher(OutboxMessageRepository repository) {
        this.repository = repository;
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
    }

    /**
     * Publish a domain event to the outbox.
     * The event will be processed asynchronously by the OutboxProcessor.
     */
    @Transactional
    public void publish(DomainEvent event, String aggregateType, String aggregateId, String tenantId) {
        try {
            String payload = objectMapper.writeValueAsString(event);
            OutboxMessage message = OutboxMessage.create(
                    tenantId,
                    event.getClass().getSimpleName(),
                    aggregateType,
                    aggregateId,
                    payload
            );
            repository.save(message);
            logger.debug("Published event to outbox: {} for aggregate {}:{}",
                    event.getClass().getSimpleName(), aggregateType, aggregateId);
        } catch (JsonProcessingException e) {
            logger.error("Failed to serialize event for outbox: {}", event.getClass().getSimpleName(), e);
            throw new RuntimeException("Failed to publish event to outbox", e);
        }
    }

    /**
     * Publish multiple domain events to the outbox.
     */
    @Transactional
    public void publishAll(Iterable<DomainEvent> events, String aggregateType, String aggregateId, String tenantId) {
        for (DomainEvent event : events) {
            publish(event, aggregateType, aggregateId, tenantId);
        }
    }
}
