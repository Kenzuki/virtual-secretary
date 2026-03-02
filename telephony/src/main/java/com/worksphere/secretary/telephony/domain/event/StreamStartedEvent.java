package com.worksphere.secretary.telephony.domain.event;

import com.worksphere.secretary.domain.core.DomainEvent;

import java.util.UUID;

/**
 * Application event published when a Twilio media stream starts.
 * <p>
 * Published by MediaStreamService.handleStart() and handled by VoiceProcessingOrchestrator.
 * Replaces the direct call to VoiceProcessingOrchestrator.initializePipeline() and
 * VoiceProcessingOrchestrator.sendInitialGreeting() to eliminate the one-way coupling
 * from MediaStreamService to VoiceProcessingOrchestrator.
 */
public class StreamStartedEvent extends DomainEvent {

    private final String streamSid;
    private final UUID callId;
    private final UUID tenantId;

    public StreamStartedEvent(String streamSid, UUID callId, UUID tenantId) {
        super();
        this.streamSid = streamSid;
        this.callId = callId;
        this.tenantId = tenantId;
    }

    public String getStreamSid() {
        return streamSid;
    }

    public UUID getCallId() {
        return callId;
    }

    public UUID getTenantId() {
        return tenantId;
    }
}
