package com.worksphere.secretary.telephony.repository;

import com.worksphere.secretary.telephony.domain.model.EscalationSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for EscalationSession entity.
 */
@Repository
public interface EscalationSessionRepository extends JpaRepository<EscalationSession, UUID> {

    /**
     * Finds an escalation session by call ID.
     *
     * @param callId the call ID
     * @return Optional containing the escalation session if found
     */
    Optional<EscalationSession> findByCallId(UUID callId);

    /**
     * Finds all escalation sessions for a tenant.
     *
     * @param tenantId the tenant ID
     * @return list of escalation sessions
     */
    List<EscalationSession> findByTenantIdOrderByCreatedAtDesc(UUID tenantId);

    /**
     * Finds active escalation sessions (INITIATED or IN_PROGRESS) for a tenant.
     *
     * @param tenantId the tenant ID
     * @return list of active escalation sessions
     */
    @Query("SELECT e FROM EscalationSession e WHERE e.tenantId = :tenantId " +
            "AND e.status IN ('INITIATED', 'IN_PROGRESS') " +
            "ORDER BY e.createdAt DESC")
    List<EscalationSession> findActiveSessionsByTenantId(@Param("tenantId") UUID tenantId);

    /**
     * Finds escalation sessions created within a time range.
     *
     * @param tenantId the tenant ID
     * @param startTime the start time
     * @param endTime the end time
     * @return list of escalation sessions
     */
    @Query("SELECT e FROM EscalationSession e WHERE e.tenantId = :tenantId " +
            "AND e.createdAt BETWEEN :startTime AND :endTime " +
            "ORDER BY e.createdAt DESC")
    List<EscalationSession> findByTenantIdAndCreatedAtBetween(
            @Param("tenantId") UUID tenantId,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime
    );

    /**
     * Counts failed escalations for a tenant within a time range.
     *
     * @param tenantId the tenant ID
     * @param startTime the start time
     * @param endTime the end time
     * @return count of failed escalations
     */
    @Query("SELECT COUNT(e) FROM EscalationSession e WHERE e.tenantId = :tenantId " +
            "AND e.status = 'FAILED' " +
            "AND e.createdAt BETWEEN :startTime AND :endTime")
    long countFailedEscalations(
            @Param("tenantId") UUID tenantId,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime
    );
}
