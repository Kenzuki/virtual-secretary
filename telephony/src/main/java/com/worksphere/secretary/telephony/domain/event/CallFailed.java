package com.worksphere.secretary.telephony.domain.event;

import com.worksphere.secretary.domain.core.DomainEvent;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Domain event published when a call fails or is not answered.
 */
public class CallFailed extends DomainEvent {

    private final UUID callId;
    private final UUID tenantId;
    private final String twilioCallSid;
    private final String reason;
    private final LocalDateTime failedAt;

    public CallFailed(
            UUID callId,
            UUID tenantId,
            String twilioCallSid,
            String reason,
            LocalDateTime failedAt
    ) {
        super();
        this.callId = Objects.requireNonNull(callId, "Call ID cannot be null");
        this.tenantId = Objects.requireNonNull(tenantId, "Tenant ID cannot be null");
        this.twilioCallSid = Objects.requireNonNull(twilioCallSid, "Twilio Call SID cannot be null");
        this.reason = Objects.requireNonNull(reason, "Failure reason cannot be null");
        this.failedAt = Objects.requireNonNull(failedAt, "Failed at timestamp cannot be null");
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

    public String getReason() {
        return reason;
    }

    public LocalDateTime getFailedAt() {
        return failedAt;
    }

    @Override
    public String toString() {
        return "CallFailed{" +
                "callId=" + callId +
                ", tenantId=" + tenantId +
                ", twilioCallSid='" + twilioCallSid + '\'' +
                ", reason='" + reason + '\'' +
                ", failedAt=" + failedAt +
                '}';
    }
}
