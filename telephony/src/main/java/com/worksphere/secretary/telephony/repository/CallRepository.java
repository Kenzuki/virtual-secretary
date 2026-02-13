package com.worksphere.secretary.telephony.repository;

import com.worksphere.secretary.telephony.domain.model.Call;
import com.worksphere.secretary.telephony.domain.model.CallStatus;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for Call aggregate.
 */
@Repository
public interface CallRepository extends JpaRepository<Call, UUID> {

    /**
     * Finds a call by Twilio Call SID.
     * Cached with 10-minute TTL to reduce DB load during active calls.
     * <p>
     * NOTE: Temporarily caching ALL results (including empty Optionals) due to Jackson/SpEL
     * incompatibility with Optional.isPresent() in cache interceptor. This is safe as
     * Redis handles Optional serialization correctly, just slightly less optimal.
     *
     * @param twilioCallSid the Twilio Call SID
     * @return Optional containing the call if found
     */
    @Cacheable(value = "calls", key = "#twilioCallSid")
    Optional<Call> findByTwilioCallSid(String twilioCallSid);

    /**
     * Finds a call by ID and tenant ID.
     * Cached with 10-minute TTL to reduce DB load during active calls.
     * <p>
     * NOTE: Temporarily caching ALL results (including empty Optionals) due to Jackson/SpEL
     * incompatibility with Optional.isPresent() in cache interceptor.
     *
     * @param id the call ID
     * @param tenantId the tenant ID
     * @return Optional containing the call if found
     */
    @Cacheable(value = "calls", key = "#id + '-' + #tenantId")
    Optional<Call> findByIdAndTenantId(UUID id, UUID tenantId);

    /**
     * Finds all calls for a tenant.
     *
     * @param tenantId the tenant ID
     * @return list of calls
     */
    List<Call> findByTenantIdOrderByCreatedAtDesc(UUID tenantId);

    /**
     * Finds active calls for a tenant (INITIATED or IN_PROGRESS).
     *
     * @param tenantId the tenant ID
     * @param statuses list of active statuses
     * @return list of active calls
     */
    List<Call> findByTenantIdAndStatusInOrderByCreatedAtDesc(
            UUID tenantId,
            List<CallStatus> statuses
    );

    /**
     * Finds calls by conversation ID.
     *
     * @param conversationId the conversation ID
     * @return list of calls linked to the conversation
     */
    List<Call> findByConversationId(UUID conversationId);

    /**
     * Finds calls by caller ID (phone number).
     *
     * @param tenantId the tenant ID
     * @param callerId the caller's phone number
     * @return list of calls from this caller
     */
    List<Call> findByTenantIdAndCallerIdOrderByCreatedAtDesc(
            UUID tenantId,
            String callerId
    );

    /**
     * Counts active calls for a tenant.
     *
     * @param tenantId the tenant ID
     * @param statuses list of active statuses
     * @return count of active calls
     */
    long countByTenantIdAndStatusIn(UUID tenantId, List<CallStatus> statuses);

    /**
     * Finds calls created within a time range.
     *
     * @param tenantId the tenant ID
     * @param startDate start of time range
     * @param endDate end of time range
     * @return list of calls in the time range
     */
    @Query("SELECT c FROM Call c WHERE c.tenantId = :tenantId " +
           "AND c.createdAt BETWEEN :startDate AND :endDate " +
           "ORDER BY c.createdAt DESC")
    List<Call> findByTenantIdAndCreatedAtBetween(
            @Param("tenantId") UUID tenantId,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate
    );

    /**
     * Finds calls with recordings.
     *
     * @param tenantId the tenant ID
     * @return list of calls that have recordings
     */
    @Query("SELECT c FROM Call c WHERE c.tenantId = :tenantId " +
           "AND c.recordingUrl IS NOT NULL " +
           "ORDER BY c.createdAt DESC")
    List<Call> findCallsWithRecordings(@Param("tenantId") UUID tenantId);

    /**
     * Checks if a call with the given Twilio Call SID exists.
     *
     * @param twilioCallSid the Twilio Call SID
     * @return true if exists
     */
    boolean existsByTwilioCallSid(String twilioCallSid);

    // Pagination methods

    /**
     * Finds all calls for tenant with pagination.
     *
     * @param tenantId the tenant ID
     * @param pageable pagination parameters
     * @return page of calls
     */
    Page<Call> findByTenantIdOrderByCreatedAtDesc(UUID tenantId, Pageable pageable);

    /**
     * Finds calls by status with pagination.
     *
     * @param tenantId the tenant ID
     * @param status the call status
     * @param pageable pagination parameters
     * @return page of calls
     */
    Page<Call> findByTenantIdAndStatusOrderByCreatedAtDesc(
            UUID tenantId,
            CallStatus status,
            Pageable pageable
    );

    /**
     * Finds calls by caller ID with pagination.
     *
     * @param tenantId the tenant ID
     * @param callerId the caller's phone number
     * @param pageable pagination parameters
     * @return page of calls
     */
    Page<Call> findByTenantIdAndCallerIdOrderByCreatedAtDesc(
            UUID tenantId,
            String callerId,
            Pageable pageable
    );

    /**
     * Finds calls within date range with pagination.
     *
     * @param tenantId the tenant ID
     * @param startDate start of time range
     * @param endDate end of time range
     * @param pageable pagination parameters
     * @return page of calls
     */
    @Query("SELECT c FROM Call c WHERE c.tenantId = :tenantId " +
           "AND c.createdAt BETWEEN :startDate AND :endDate " +
           "ORDER BY c.createdAt DESC")
    Page<Call> findByTenantIdAndCreatedAtBetweenOrderByCreatedAtDesc(
            @Param("tenantId") UUID tenantId,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate,
            Pageable pageable
    );

    /**
     * Finds calls with recordings (paginated).
     *
     * @param tenantId the tenant ID
     * @param pageable pagination parameters
     * @return page of calls with recordings
     */
    @Query("SELECT c FROM Call c WHERE c.tenantId = :tenantId " +
           "AND c.recordingUrl IS NOT NULL " +
           "ORDER BY c.createdAt DESC")
    Page<Call> findCallsWithRecordings(@Param("tenantId") UUID tenantId, Pageable pageable);

    // Statistics methods

    /**
     * Counts total calls for tenant.
     *
     * @param tenantId the tenant ID
     * @return count of calls
     */
    long countByTenantId(UUID tenantId);

    /**
     * Counts calls by status.
     *
     * @param tenantId the tenant ID
     * @param status the call status
     * @return count of calls with this status
     */
    @Query("SELECT COUNT(c) FROM Call c WHERE c.tenantId = :tenantId AND c.status = :status")
    long countByTenantIdAndStatus(@Param("tenantId") UUID tenantId, @Param("status") CallStatus status);

    /**
     * Gets average call duration for completed calls.
     * Cached with 1-hour TTL as statistics change infrequently.
     *
     * @param tenantId the tenant ID
     * @return average duration in seconds
     */
    @Cacheable(value = "statistics", key = "'avgDuration-' + #tenantId", unless = "#result == null")
    @Query("SELECT AVG(c.duration) FROM Call c WHERE c.tenantId = :tenantId " +
           "AND c.status = 'COMPLETED' AND c.duration IS NOT NULL")
    Double getAverageDuration(@Param("tenantId") UUID tenantId);

    /**
     * Gets total call duration for completed calls.
     * Cached with 1-hour TTL as statistics change infrequently.
     *
     * @param tenantId the tenant ID
     * @return total duration in seconds
     */
    @Cacheable(value = "statistics", key = "'totalDuration-' + #tenantId", unless = "#result == null")
    @Query("SELECT SUM(c.duration) FROM Call c WHERE c.tenantId = :tenantId AND c.status = 'COMPLETED'")
    Integer getTotalDuration(@Param("tenantId") UUID tenantId);

    /**
     * Finds top callers by call count.
     * Cached with 1-hour TTL as statistics change infrequently.
     *
     * @param tenantId the tenant ID
     * @param pageable pagination (use to limit results)
     * @return list of [callerId, count] arrays
     */
    @Cacheable(value = "statistics", key = "'topCallers-' + #tenantId + '-' + #pageable.pageSize")
    @Query("SELECT c.callerId as callerId, COUNT(c) as count " +
           "FROM Call c WHERE c.tenantId = :tenantId " +
           "GROUP BY c.callerId ORDER BY count DESC")
    List<Object[]> findTopCallers(@Param("tenantId") UUID tenantId, Pageable pageable);
}
