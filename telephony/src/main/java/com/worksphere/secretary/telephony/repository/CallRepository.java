package com.worksphere.secretary.telephony.repository;

import com.worksphere.secretary.telephony.domain.model.Call;
import com.worksphere.secretary.telephony.domain.model.CallStatus;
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
     *
     * @param twilioCallSid the Twilio Call SID
     * @return Optional containing the call if found
     */
    Optional<Call> findByTwilioCallSid(String twilioCallSid);

    /**
     * Finds a call by ID and tenant ID.
     *
     * @param id the call ID
     * @param tenantId the tenant ID
     * @return Optional containing the call if found
     */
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
}
