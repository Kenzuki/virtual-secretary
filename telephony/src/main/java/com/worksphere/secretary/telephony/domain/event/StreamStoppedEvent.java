package com.worksphere.secretary.telephony.domain.event;

import com.worksphere.secretary.domain.core.DomainEvent;

/**
 * Application event published when a Twilio media stream stops.
 * <p>
 * Published by MediaStreamService.handleStop() and handled by VoiceProcessingOrchestrator.
 * Replaces the direct call to VoiceProcessingOrchestrator.finalizePipeline() to eliminate
 * the one-way coupling from MediaStreamService to VoiceProcessingOrchestrator.
 */
public class StreamStoppedEvent extends DomainEvent {

    private final String streamSid;

    public StreamStoppedEvent(String streamSid) {
        super();
        this.streamSid = streamSid;
    }

    public String getStreamSid() {
        return streamSid;
    }
}
