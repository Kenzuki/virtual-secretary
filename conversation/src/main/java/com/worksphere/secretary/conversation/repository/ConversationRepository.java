package com.worksphere.secretary.conversation.repository;

import com.worksphere.secretary.conversation.domain.model.Conversation;
import com.worksphere.secretary.conversation.domain.model.ConversationState;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for Conversation aggregate root.
 * Provides multi-tenant isolated data access.
 */
@Repository
public interface ConversationRepository extends JpaRepository<Conversation, UUID> {

    /**
     * Finds a conversation by ID with tenant isolation.
     *
     * @param id the conversation ID
     * @param tenantId the tenant ID
     * @return Optional containing the conversation if found and belongs to the tenant
     */
    Optional<Conversation> findByIdAndTenantId(UUID id, UUID tenantId);

    /**
     * Finds active conversations for a tenant, paginated.
     * Active means: state != GOODBYE and endedAt IS NULL.
     * Uses an entity graph to JOIN FETCH turns in a single query, eliminating N+1.
     *
     * @param tenantId the tenant ID
     * @param pageable pagination / sorting parameters
     * @return page of active conversations with turns pre-loaded
     */
    @EntityGraph(attributePaths = {"turns"})
    @Query("SELECT c FROM Conversation c WHERE c.tenantId = :tenantId AND c.state != 'GOODBYE' AND c.endedAt IS NULL")
    Page<Conversation> findActiveConversations(@Param("tenantId") UUID tenantId, Pageable pageable);

    /**
     * Finds all conversations in a specific state for a tenant.
     *
     * @param tenantId the tenant ID
     * @param state the conversation state
     * @return list of conversations in the given state
     */
    List<Conversation> findByTenantIdAndState(UUID tenantId, ConversationState state);

    /**
     * Finds conversations for a tenant within a time range.
     *
     * @param tenantId the tenant ID
     * @param startTime start of time range (inclusive)
     * @param endTime end of time range (inclusive)
     * @return list of conversations created within the time range
     */
    List<Conversation> findByTenantIdAndCreatedAtBetween(UUID tenantId, LocalDateTime startTime, LocalDateTime endTime);

    /**
     * Counts active conversations for a tenant.
     *
     * @param tenantId the tenant ID
     * @return count of active conversations
     */
    @Query("SELECT COUNT(c) FROM Conversation c WHERE c.tenantId = :tenantId AND c.state != 'GOODBYE' AND c.endedAt IS NULL")
    long countActiveConversations(@Param("tenantId") UUID tenantId);
}
