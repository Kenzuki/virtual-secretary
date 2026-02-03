package com.worksphere.secretary.telephony.domain.event;

import com.worksphere.secretary.domain.core.DomainEvent;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Domain event published when a call is answered.
 */
public class CallAnswered extends DomainEvent {

    private final UUID callId;
    private final UUID tenantId;
    private final String twilioCallSid;
    private final LocalDateTime answeredAt;

    public CallAnswered(
            UUID callId,
            UUID tenantId,
            String twilioCallSid,
            LocalDateTime answeredAt
    ) {
        super();
        this.callId = Objects.requireNonNull(callId, "Call ID cannot be null");
        this.tenantId = Objects.requireNonNull(tenantId, "Tenant ID cannot be null");
        this.twilioCallSid = Objects.requireNonNull(twilioCallSid, "Twilio Call SID cannot be null");
        this.answeredAt = Objects.requireNonNull(answeredAt, "Answered at timestamp cannot be null");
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

    public LocalDateTime getAnsweredAt() {
        return answeredAt;
    }

    @Override
    public String toString() {
        return "CallAnswered{" +
                "callId=" + callId +
                ", tenantId=" + tenantId +
                ", twilioCallSid='" + twilioCallSid + '\'' +
                ", answeredAt=" + answeredAt +
                '}';
    }
}
