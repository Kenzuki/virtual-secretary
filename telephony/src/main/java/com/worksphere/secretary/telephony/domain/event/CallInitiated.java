package com.worksphere.secretary.telephony.domain.event;

import com.worksphere.secretary.domain.core.DomainEvent;
import com.worksphere.secretary.telephony.domain.model.CallDirection;
import com.worksphere.secretary.telephony.infrastructure.logging.LogMasker;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Domain event published when a call is initiated.
 */
public class CallInitiated extends DomainEvent {

    private final UUID callId;
    private final UUID tenantId;
    private final String twilioCallSid;
    private final String callerId;
    private final CallDirection direction;
    private final LocalDateTime timestamp;

    public CallInitiated(
            UUID callId,
            UUID tenantId,
            String twilioCallSid,
            String callerId,
            CallDirection direction,
            LocalDateTime timestamp
    ) {
        super();
        this.callId = Objects.requireNonNull(callId, "Call ID cannot be null");
        this.tenantId = Objects.requireNonNull(tenantId, "Tenant ID cannot be null");
        this.twilioCallSid = Objects.requireNonNull(twilioCallSid, "Twilio Call SID cannot be null");
        this.callerId = Objects.requireNonNull(callerId, "Caller ID cannot be null");
        this.direction = Objects.requireNonNull(direction, "Direction cannot be null");
        this.timestamp = Objects.requireNonNull(timestamp, "Timestamp cannot be null");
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

    public String getCallerId() {
        return callerId;
    }

    public CallDirection getDirection() {
        return direction;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    @Override
    public String toString() {
        return "CallInitiated{" +
                "callId=" + callId +
                ", tenantId=" + tenantId +
                ", twilioCallSid='" + twilioCallSid + '\'' +
                ", callerId='" + LogMasker.maskPhoneNumber(callerId) + '\'' +
                ", direction=" + direction +
                ", timestamp=" + timestamp +
                '}';
    }
}
