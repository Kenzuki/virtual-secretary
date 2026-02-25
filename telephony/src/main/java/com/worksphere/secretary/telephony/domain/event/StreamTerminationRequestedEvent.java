package com.worksphere.secretary.telephony.domain.event;

import com.worksphere.secretary.domain.core.DomainEvent;

/**
 * Application event published when a stream should be terminated after goodbye or escalation.
 * <p>
 * Published by VoiceProcessingOrchestrator and handled by MediaStreamService.
 * Replaces the direct call to MediaStreamService.markPendingTermination() to break
 * the circular bean dependency.
 */
public class StreamTerminationRequestedEvent extends DomainEvent {

    private final String streamSid;

    public StreamTerminationRequestedEvent(String streamSid) {
        super();
        this.streamSid = streamSid;
    }

    public String getStreamSid() {
        return streamSid;
    }
}
