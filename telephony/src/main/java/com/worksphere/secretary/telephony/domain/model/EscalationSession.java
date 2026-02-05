package com.worksphere.secretary.telephony.domain.model;

import com.worksphere.secretary.domain.core.Entity;
import com.worksphere.secretary.tenant.domain.EscalationPolicy;
import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Entity representing an escalation session for transferring calls to human agents.
 * <p>
 * Tracks the execution of escalation policies including transfers, voicemail, and messages.
 * Used for audit trail and monitoring escalation success/failure.
 */
@jakarta.persistence.Entity
@Table(name = "escalation_sessions")
public class EscalationSession extends Entity<UUID> {

    public enum Status {
        INITIATED,
        IN_PROGRESS,
        COMPLETED,
        FAILED
    }

    @Column(name = "call_id", nullable = false)
    private UUID callId;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Enumerated(EnumType.STRING)
    @Column(name = "strategy", nullable = false, length = 50)
    private EscalationPolicy.Strategy strategy;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private Status status;

    @Column(name = "target_number", length = 20)
    private String targetNumber;

    @Column(name = "recording_url", length = 500)
    private String recordingUrl;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String failureReason;

    /**
     * JPA constructor.
     */
    protected EscalationSession() {
        super();
    }

    /**
     * Private constructor for creating a new escalation session.
     */
    private EscalationSession(
            UUID callId,
            UUID tenantId,
            EscalationPolicy.Strategy strategy,
            String targetNumber
    ) {
        super(UUID.randomUUID());
        this.callId = Objects.requireNonNull(callId, "Call ID cannot be null");
        this.tenantId = Objects.requireNonNull(tenantId, "Tenant ID cannot be null");
        this.strategy = Objects.requireNonNull(strategy, "Strategy cannot be null");
        this.targetNumber = targetNumber;
        this.status = Status.INITIATED;
        this.createdAt = LocalDateTime.now();
    }

    /**
     * Factory method for initiating a new escalation session.
     *
     * @param callId the call identifier
     * @param tenantId the tenant identifier
     * @param strategy the escalation strategy to use
     * @param targetNumber the target phone number (for TRANSFER_TO_NUMBER strategy)
     * @return a new EscalationSession instance
     */
    public static EscalationSession initiate(
            UUID callId,
            UUID tenantId,
            EscalationPolicy.Strategy strategy,
            String targetNumber
    ) {
        return new EscalationSession(callId, tenantId, strategy, targetNumber);
    }

    /**
     * Marks the session as in progress.
     */
    public void markInProgress() {
        if (this.status != Status.INITIATED) {
            throw new IllegalStateException("Can only mark INITIATED sessions as in progress");
        }
        this.status = Status.IN_PROGRESS;
    }

    /**
     * Marks the session as completed.
     *
     * @param recordingUrl optional recording URL (for voicemail/message strategies)
     */
    public void complete(String recordingUrl) {
        if (this.status == Status.COMPLETED || this.status == Status.FAILED) {
            throw new IllegalStateException("Cannot complete a session that is already terminal");
        }
        this.status = Status.COMPLETED;
        this.recordingUrl = recordingUrl;
        this.completedAt = LocalDateTime.now();
    }

    /**
     * Marks the session as failed.
     *
     * @param reason the failure reason
     */
    public void fail(String reason) {
        Objects.requireNonNull(reason, "Failure reason cannot be null");
        if (this.status == Status.COMPLETED || this.status == Status.FAILED) {
            throw new IllegalStateException("Cannot fail a session that is already terminal");
        }
        this.status = Status.FAILED;
        this.failureReason = reason;
        this.completedAt = LocalDateTime.now();
    }

    /**
     * Updates the recording URL after recording is available.
     *
     * @param recordingUrl the recording URL
     */
    public void updateRecordingUrl(String recordingUrl) {
        Objects.requireNonNull(recordingUrl, "Recording URL cannot be null");
        this.recordingUrl = recordingUrl;
    }

    // Getters

    public UUID getCallId() {
        return callId;
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public EscalationPolicy.Strategy getStrategy() {
        return strategy;
    }

    public Status getStatus() {
        return status;
    }

    public String getTargetNumber() {
        return targetNumber;
    }

    public String getRecordingUrl() {
        return recordingUrl;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public boolean isTerminal() {
        return status == Status.COMPLETED || status == Status.FAILED;
    }

    public boolean hasRecording() {
        return recordingUrl != null;
    }
}
