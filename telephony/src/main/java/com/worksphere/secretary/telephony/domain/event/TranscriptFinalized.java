package com.worksphere.secretary.telephony.domain.event;

import com.worksphere.secretary.domain.core.DomainEvent;

import java.util.UUID;

/**
 * Domain event fired when a full transcript is finalized at the end of a media stream.
 * This contains the complete transcript accumulated from all final segments.
 */
public class TranscriptFinalized extends DomainEvent {

    private final String streamSessionId;
    private final UUID callId;
    private final String fullTranscript;
    private final double averageConfidence;

    public TranscriptFinalized(
            String streamSessionId,
            UUID callId,
            String fullTranscript,
            double averageConfidence
    ) {
        super();
        if (streamSessionId == null || streamSessionId.isBlank()) {
            throw new IllegalArgumentException("Stream session ID must not be blank");
        }
        if (callId == null) {
            throw new IllegalArgumentException("Call ID must not be null");
        }
        if (fullTranscript == null) {
            throw new IllegalArgumentException("Full transcript must not be null");
        }
        if (averageConfidence < 0.0 || averageConfidence > 1.0) {
            throw new IllegalArgumentException("Average confidence must be between 0.0 and 1.0");
        }

        this.streamSessionId = streamSessionId;
        this.callId = callId;
        this.fullTranscript = fullTranscript;
        this.averageConfidence = averageConfidence;
    }

    public String getStreamSessionId() {
        return streamSessionId;
    }

    public UUID getCallId() {
        return callId;
    }

    public String getFullTranscript() {
        return fullTranscript;
    }

    public double getAverageConfidence() {
        return averageConfidence;
    }
}
