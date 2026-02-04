package com.worksphere.secretary.telephony.domain.model;

/**
 * Status of a media stream session.
 * Represents the lifecycle of a WebSocket streaming connection with Twilio.
 */
public enum StreamStatus {
    /**
     * WebSocket connection established, waiting for stream start.
     */
    CONNECTED,

    /**
     * Stream is actively receiving/sending audio chunks.
     */
    ACTIVE,

    /**
     * Stream has been stopped normally.
     */
    STOPPED,

    /**
     * Stream encountered an error.
     */
    ERROR;

    /**
     * @return true if the stream is actively processing audio
     */
    public boolean isActive() {
        return this == ACTIVE;
    }

    /**
     * @return true if the stream is in a final state (stopped or error)
     */
    public boolean isTerminal() {
        return this == STOPPED || this == ERROR;
    }
}
