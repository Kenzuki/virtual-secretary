package com.worksphere.secretary.telephony.domain.model;

import java.time.Instant;

/**
 * Value object representing a single transcript segment from STT service.
 * Can be either interim (partial, subject to change) or final (confirmed).
 */
public record TranscriptSegment(
        String text,
        double confidence,
        boolean isFinal,
        Instant timestamp,
        long sequenceNumber
) {
    public TranscriptSegment {
        if (text == null) {
            throw new IllegalArgumentException("Transcript text must not be null");
        }
        if (confidence < 0.0 || confidence > 1.0) {
            throw new IllegalArgumentException("Confidence must be between 0.0 and 1.0, got: " + confidence);
        }
        if (timestamp == null) {
            throw new IllegalArgumentException("Timestamp must not be null");
        }
        if (sequenceNumber < 0) {
            throw new IllegalArgumentException("Sequence number must not be negative");
        }
    }

    /**
     * Creates a final transcript segment with high confidence.
     */
    public static TranscriptSegment finalSegment(String text, double confidence, long sequenceNumber) {
        return new TranscriptSegment(text, confidence, true, Instant.now(), sequenceNumber);
    }

    /**
     * Creates an interim transcript segment (partial result).
     */
    public static TranscriptSegment interimSegment(String text, double confidence, long sequenceNumber) {
        return new TranscriptSegment(text, confidence, false, Instant.now(), sequenceNumber);
    }
}
