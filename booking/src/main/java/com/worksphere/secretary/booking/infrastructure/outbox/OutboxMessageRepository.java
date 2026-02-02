package com.worksphere.secretary.booking.infrastructure.outbox;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Repository for outbox messages.
 */
@Repository
public interface OutboxMessageRepository extends JpaRepository<OutboxMessage, UUID> {

    /**
     * Find pending messages that are ready to be processed.
     */
    @Query("""
        SELECT m FROM OutboxMessage m
        WHERE m.status = 'PENDING'
        AND m.scheduledAt <= :currentTime
        ORDER BY m.createdAt ASC
        """)
    List<OutboxMessage> findPendingMessages(@Param("currentTime") Instant currentTime);

    /**
     * Find pending messages for a specific tenant.
     */
    List<OutboxMessage> findByTenantIdAndStatus(String tenantId, OutboxStatus status);

    /**
     * Find failed messages.
     */
    List<OutboxMessage> findByStatusOrderByCreatedAtDesc(OutboxStatus status);

    /**
     * Count pending messages.
     */
    long countByStatus(OutboxStatus status);

    /**
     * Delete processed messages older than a specific date (for cleanup).
     */
    void deleteByStatusAndProcessedAtBefore(OutboxStatus status, Instant before);
}
