package com.worksphere.secretary.conversation.repository;

import com.worksphere.secretary.conversation.domain.model.ConversationTokenUsage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Repository for ConversationTokenUsage entity.
 * Provides queries for token usage analytics and billing.
 */
@Repository
public interface TokenUsageRepository extends JpaRepository<ConversationTokenUsage, UUID> {

    /**
     * Sums total tokens consumed by a tenant since a given time.
     * Useful for billing and quota management.
     *
     * @param tenantId The tenant ID
     * @param since    The start time (inclusive)
     * @return Total tokens consumed, or 0 if no records found
     */
    @Query("SELECT COALESCE(SUM(t.totalTokens), 0) FROM ConversationTokenUsage t " +
           "WHERE t.tenantId = :tenantId AND t.createdAt >= :since")
    long sumTokensByTenantSince(@Param("tenantId") UUID tenantId, @Param("since") Instant since);

    /**
     * Counts the number of API requests made by a tenant since a given time.
     *
     * @param tenantId The tenant ID
     * @param since    The start time (inclusive)
     * @return Number of requests, or 0 if no records found
     */
    @Query("SELECT COUNT(t) FROM ConversationTokenUsage t " +
           "WHERE t.tenantId = :tenantId AND t.createdAt >= :since")
    long countRequestsByTenantSince(@Param("tenantId") UUID tenantId, @Param("since") Instant since);

    /**
     * Finds all token usage records for a specific conversation.
     * Useful for per-conversation analytics.
     *
     * @param conversationId The conversation ID
     * @return List of token usage records for the conversation
     */
    List<ConversationTokenUsage> findByConversationIdOrderByCreatedAtAsc(UUID conversationId);

    /**
     * Finds all token usage records for a tenant within a time range.
     * Useful for generating reports and analytics.
     *
     * @param tenantId The tenant ID
     * @param startTime Start of time range (inclusive)
     * @param endTime   End of time range (inclusive)
     * @return List of token usage records within the time range
     */
    List<ConversationTokenUsage> findByTenantIdAndCreatedAtBetweenOrderByCreatedAtDesc(
            UUID tenantId,
            Instant startTime,
            Instant endTime
    );

    /**
     * Sums prompt tokens consumed by a tenant since a given time.
     *
     * @param tenantId The tenant ID
     * @param since    The start time (inclusive)
     * @return Total prompt tokens consumed, or 0 if no records found
     */
    @Query("SELECT COALESCE(SUM(t.promptTokens), 0) FROM ConversationTokenUsage t " +
           "WHERE t.tenantId = :tenantId AND t.createdAt >= :since")
    long sumPromptTokensByTenantSince(@Param("tenantId") UUID tenantId, @Param("since") Instant since);

    /**
     * Sums completion tokens consumed by a tenant since a given time.
     *
     * @param tenantId The tenant ID
     * @param since    The start time (inclusive)
     * @return Total completion tokens consumed, or 0 if no records found
     */
    @Query("SELECT COALESCE(SUM(t.completionTokens), 0) FROM ConversationTokenUsage t " +
           "WHERE t.tenantId = :tenantId AND t.createdAt >= :since")
    long sumCompletionTokensByTenantSince(@Param("tenantId") UUID tenantId, @Param("since") Instant since);
}
