package com.worksphere.secretary.telephony.domain.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.worksphere.secretary.conversation.domain.model.CallerId;
import com.worksphere.secretary.domain.core.AggregateRoot;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.domain.event.CallAnswered;
import com.worksphere.secretary.telephony.domain.event.CallEnded;
import com.worksphere.secretary.telephony.domain.event.CallFailed;
import com.worksphere.secretary.telephony.domain.event.CallInitiated;
import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Aggregate root representing a phone call.
 * <p>
 * Manages the lifecycle of a phone call including status transitions,
 * recording management, and conversation linkage.
 */
@Entity
@Table(name = "calls")
@JsonIgnoreProperties({"domainEvents"})
public class Call extends AggregateRoot<UUID> {

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @JsonProperty
    @Column(name = "twilio_call_sid", nullable = false, unique = true, length = 34)
    private String twilioCallSid;

    @JsonProperty
    @Column(name = "caller_id", nullable = false, length = 100)
    private String callerId;

    @Column(name = "recipient_number", length = 20)
    private String recipientNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "direction", nullable = false, length = 10)
    private CallDirection direction;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private CallStatus status;

    @Column(name = "conversation_id")
    private UUID conversationId;

    @Column(name = "recording_url", length = 500)
    private String recordingUrl;

    @Column(name = "recording_duration")
    private Integer recordingDuration;

    @Column(name = "recording_sid", length = 64)
    private String recordingSid;

    @Column(name = "duration")
    private Integer duration;

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "answered_at")
    private LocalDateTime answeredAt;

    @Column(name = "ended_at")
    private LocalDateTime endedAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    /**
     * JPA constructor.
     */
    protected Call() {
        super();
    }

    /**
     * Private constructor for creating a new Call.
     */
    private Call(
            UUID tenantId,
            TwilioCallSid twilioCallSid,
            CallerId callerId,
            String recipientNumber,
            CallDirection direction
    ) {
        super(UUID.randomUUID());
        this.tenantId = Objects.requireNonNull(tenantId, "Tenant ID cannot be null");
        this.twilioCallSid = Objects.requireNonNull(twilioCallSid, "Twilio Call SID cannot be null").value();
        this.callerId = Objects.requireNonNull(callerId, "Caller ID cannot be null").phoneNumber();
        this.recipientNumber = recipientNumber;
        this.direction = Objects.requireNonNull(direction, "Call direction cannot be null");
        this.status = CallStatus.INITIATED;
        this.startedAt = LocalDateTime.now();
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Factory method for initiating a new call.
     *
     * @param tenantId the tenant identifier
     * @param twilioCallSid the Twilio Call SID
     * @param callerId the caller's phone number
     * @param recipientNumber the recipient's phone number (null for inbound calls)
     * @param direction the call direction
     * @return a new Call instance
     */
    public static Call initiate(
            UUID tenantId,
            TwilioCallSid twilioCallSid,
            CallerId callerId,
            String recipientNumber,
            CallDirection direction
    ) {
        Call call = new Call(tenantId, twilioCallSid, callerId, recipientNumber, direction);

        // Register domain event
        call.registerEvent(new CallInitiated(
                call.getId(),
                tenantId,
                twilioCallSid.value(),
                callerId.phoneNumber(),
                direction,
                call.startedAt
        ));

        return call;
    }

    /**
     * Answers the call (transition from INITIATED to IN_PROGRESS).
     *
     * @return Result with this Call if successful, or failure message
     */
    public Result<Call> answer() {
        if (this.status != CallStatus.INITIATED) {
            return Result.failure("Cannot answer call in status: " + this.status);
        }

        this.status = CallStatus.IN_PROGRESS;
        this.answeredAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();

        // Register domain event
        registerEvent(new CallAnswered(
                this.id,
                this.tenantId,
                this.twilioCallSid,
                this.answeredAt
        ));

        return Result.success(this);
    }

    /**
     * Ends the call (transition to COMPLETED).
     *
     * @param callDuration the duration of the call
     * @return Result with this Call if successful, or failure message
     */
    public Result<Call> end(CallDuration callDuration) {
        Objects.requireNonNull(callDuration, "Call duration cannot be null");

        if (this.status.isTerminal()) {
            return Result.failure("Cannot end call that is already in terminal state: " + this.status);
        }

        this.status = CallStatus.COMPLETED;
        this.duration = callDuration.seconds();
        this.endedAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();

        // Register domain event
        registerEvent(new CallEnded(
                this.id,
                this.tenantId,
                this.twilioCallSid,
                callDuration.seconds(),
                this.endedAt
        ));

        return Result.success(this);
    }

    /**
     * Marks the call as failed.
     *
     * @param reason the failure reason
     * @return Result with this Call if successful, or failure message
     */
    public Result<Call> fail(String reason) {
        Objects.requireNonNull(reason, "Failure reason cannot be null");

        if (this.status.isTerminal()) {
            return Result.failure("Cannot fail call that is already in terminal state: " + this.status);
        }

        // Determine appropriate terminal status

        this.status = reason.toLowerCase().contains("no answer")
                ? CallStatus.NO_ANSWER
                : CallStatus.FAILED;
        this.endedAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();

        // Register domain event
        registerEvent(new CallFailed(
                this.id,
                this.tenantId,
                this.twilioCallSid,
                reason,
                this.endedAt
        ));

        return Result.success(this);
    }

    /**
     * Attaches recording information to the call.
     *
     * @param recordingUrl the URL of the recording
     * @param durationSeconds the duration of the recording in seconds
     * @param recordingSid the Twilio Recording SID (nullable — stored if provided)
     */
    public void attachRecording(String recordingUrl, int durationSeconds, String recordingSid) {
        Objects.requireNonNull(recordingUrl, "Recording URL cannot be null");
        if (durationSeconds < 0) {
            throw new IllegalArgumentException("Recording duration cannot be negative");
        }

        this.recordingUrl = recordingUrl;
        this.recordingDuration = durationSeconds;
        this.recordingSid = recordingSid;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Links this call to a conversation.
     *
     * @param conversationId the conversation identifier
     */
    public void linkConversation(UUID conversationId) {
        Objects.requireNonNull(conversationId, "Conversation ID cannot be null");
        if (this.conversationId != null) {
            throw new IllegalStateException("Call is already linked to conversation: " + this.conversationId);
        }

        this.conversationId = conversationId;
        this.updatedAt = LocalDateTime.now();
    }

    // Getters

    public UUID getTenantId() {
        return tenantId;
    }

    @JsonIgnore
    public TwilioCallSid getTwilioCallSid() {
        return TwilioCallSid.of(twilioCallSid);
    }

    @JsonIgnore
    public CallerId getCallerId() {
        return CallerId.of(callerId);
    }

    public String getRecipientNumber() {
        return recipientNumber;
    }

    public CallDirection getDirection() {
        return direction;
    }

    public CallStatus getStatus() {
        return status;
    }

    public UUID getConversationId() {
        return conversationId;
    }

    public String getRecordingUrl() {
        return recordingUrl;
    }

    public Integer getRecordingDuration() {
        return recordingDuration;
    }

    public String getRecordingSid() {
        return recordingSid;
    }

    public Integer getDuration() {
        return duration;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public LocalDateTime getAnsweredAt() {
        return answeredAt;
    }

    public LocalDateTime getEndedAt() {
        return endedAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public boolean hasRecording() {
        return recordingUrl != null;
    }

    public boolean isLinkedToConversation() {
        return conversationId != null;
    }

    public boolean isActive() {
        return status.isActive();
    }

    public boolean isTerminal() {
        return status.isTerminal();
    }

    /**
     * Clears recording data (for GDPR deletion).
     */
    public void clearRecording() {
        this.recordingUrl = null;
        this.recordingDuration = null;
        this.recordingSid = null;
        this.updatedAt = LocalDateTime.now();
    }
}
