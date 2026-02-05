package com.worksphere.secretary.telephony.application;

/**
 * Represents the degradation level of the voice processing pipeline.
 * <p>
 * Stage 10.1 - Phase 4: Graceful Degradation
 * <p>
 * The pipeline can operate at different degradation levels depending on
 * which services are experiencing issues:
 * <ul>
 * <li>NORMAL: All services operational</li>
 * <li>MINOR: Single TTS failure, fallback to Twilio TTS</li>
 * <li>MODERATE: Multiple errors, offer escalation proactively</li>
 * <li>CRITICAL: Critical failures, force escalation</li>
 * </ul>
 */
public enum DegradationLevel {
    /**
     * Normal operation - all services working correctly.
     * Using ElevenLabs TTS, full AI conversation capabilities.
     */
    NORMAL(0),

    /**
     * Minor degradation - ElevenLabs TTS failing.
     * Fallback to Twilio TTS, continue conversation with degraded quality.
     */
    MINOR(1),

    /**
     * Moderate degradation - multiple service failures.
     * Proactively offer escalation to user, use simplified conversation flow.
     */
    MODERATE(2),

    /**
     * Critical degradation - severe failures affecting core functionality.
     * Force escalation or call termination, use pre-recorded messages only.
     */
    CRITICAL(3);

    private final int severity;

    DegradationLevel(int severity) {
        this.severity = severity;
    }

    /**
     * Gets the severity level (0 = best, 3 = worst).
     */
    public int getSeverity() {
        return severity;
    }

    /**
     * Checks if this level is worse than another level.
     */
    public boolean isWorseThan(DegradationLevel other) {
        return this.severity > other.severity;
    }

    /**
     * Checks if this level is at least as severe as another level.
     */
    public boolean isAtLeast(DegradationLevel other) {
        return this.severity >= other.severity;
    }
}
