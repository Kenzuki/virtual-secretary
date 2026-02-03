package com.worksphere.secretary.telephony.domain.event;

import com.worksphere.secretary.domain.core.DomainEvent;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Domain event published when a call ends successfully.
 */
public class CallEnded extends DomainEvent {

    private final UUID callId;
    private final UUID tenantId;
    private final String twilioCallSid;
    private final int durationSeconds;
    private final LocalDateTime endedAt;

    public CallEnded(
            UUID callId,
            UUID tenantId,
            String twilioCallSid,
            int durationSeconds,
            LocalDateTime endedAt
    ) {
        super();
        this.callId = Objects.requireNonNull(callId, "Call ID cannot be null");
        this.tenantId = Objects.requireNonNull(tenantId, "Tenant ID cannot be null");
        this.twilioCallSid = Objects.requireNonNull(twilioCallSid, "Twilio Call SID cannot be null");
        this.durationSeconds = durationSeconds;
        this.endedAt = Objects.requireNonNull(endedAt, "Ended at timestamp cannot be null");
    }

    public UUID getCallId() {
        return callId;
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public String getTwilioCallSid() {
        return twilioCallSid;
    }

    public int getDurationSeconds() {
        return durationSeconds;
    }

    public LocalDateTime getEndedAt() {
        return endedAt;
    }

    @Override
    public String toString() {
        return "CallEnded{" +
                "callId=" + callId +
                ", tenantId=" + tenantId +
                ", twilioCallSid='" + twilioCallSid + '\'' +
                ", durationSeconds=" + durationSeconds +
                ", endedAt=" + endedAt +
                '}';
    }
}
