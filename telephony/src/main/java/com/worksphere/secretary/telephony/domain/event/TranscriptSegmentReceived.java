package com.worksphere.secretary.telephony.domain.event;

import com.worksphere.secretary.domain.core.DomainEvent;

import java.util.UUID;

/**
 * Domain event fired when a transcript segment is received from STT service.
 * Includes both interim and final segments.
 */
public class TranscriptSegmentReceived extends DomainEvent {

    private final String streamSessionId;
    private final UUID callId;
    private final String text;
    private final double confidence;
    private final boolean isFinal;

    public TranscriptSegmentReceived(
            String streamSessionId,
            UUID callId,
            String text,
            double confidence,
            boolean isFinal
    ) {
        super();
        if (streamSessionId == null || streamSessionId.isBlank()) {
            throw new IllegalArgumentException("Stream session ID must not be blank");
        }
        if (callId == null) {
            throw new IllegalArgumentException("Call ID must not be null");
        }
        if (text == null) {
            throw new IllegalArgumentException("Text must not be null");
        }
        if (confidence < 0.0 || confidence > 1.0) {
            throw new IllegalArgumentException("Confidence must be between 0.0 and 1.0");
        }

        this.streamSessionId = streamSessionId;
        this.callId = callId;
        this.text = text;
        this.confidence = confidence;
        this.isFinal = isFinal;
    }

    public String getStreamSessionId() {
        return streamSessionId;
    }

    public UUID getCallId() {
        return callId;
    }

    public String getText() {
        return text;
    }

    public double getConfidence() {
        return confidence;
    }

    public boolean isFinal() {
        return isFinal;
    }
}
