package com.worksphere.secretary.telephony.domain.event;

import com.worksphere.secretary.domain.core.DomainEvent;

/**
 * Application event published when a Twilio mark message should be sent over WebSocket.
 * <p>
 * Published by VoiceProcessingOrchestrator and handled by MediaStreamService.
 * Replaces the direct call to MediaStreamService.sendMarkAndRegister() to break
 * the circular bean dependency. Dispatched synchronously (no @Async) so the mark
 * is sent before awaitMark() is called.
 */
public class TwilioMarkSendRequestedEvent extends DomainEvent {

    private final String streamSid;
    private final String markName;

    public TwilioMarkSendRequestedEvent(String streamSid, String markName) {
        super();
        this.streamSid = streamSid;
        this.markName = markName;
    }

    public String getStreamSid() {
        return streamSid;
    }

    public String getMarkName() {
        return markName;
    }
}
