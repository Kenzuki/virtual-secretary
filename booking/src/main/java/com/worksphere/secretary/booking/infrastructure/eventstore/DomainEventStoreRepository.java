package com.worksphere.secretary.booking.infrastructure.eventstore;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Repository for storing and retrieving domain events.
 */
@Repository
public interface DomainEventStoreRepository extends JpaRepository<StoredDomainEvent, UUID> {

    /**
     * Find all events for a specific aggregate.
     */
    List<StoredDomainEvent> findByAggregateTypeAndAggregateIdOrderByOccurredOnAsc(
            String aggregateType,
            String aggregateId
    );

    /**
     * Find events for a tenant.
     */
    List<StoredDomainEvent> findByTenantIdOrderByOccurredOnDesc(String tenantId);

    /**
     * Find events by type for a tenant.
     */
    List<StoredDomainEvent> findByTenantIdAndEventTypeOrderByOccurredOnDesc(
            String tenantId,
            String eventType
    );

    /**
     * Find events that occurred after a specific timestamp.
     */
    @Query("""
        SELECT e FROM StoredDomainEvent e
        WHERE e.tenantId = :tenantId
        AND e.occurredOn > :afterTimestamp
        ORDER BY e.occurredOn ASC
        """)
    List<StoredDomainEvent> findEventsSince(
            @Param("tenantId") String tenantId,
            @Param("afterTimestamp") Instant afterTimestamp
    );

    /**
     * Count events by tenant.
     */
    long countByTenantId(String tenantId);
}
