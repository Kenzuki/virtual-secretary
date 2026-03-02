package com.worksphere.secretary.telephony.application;

/**
 * Tracks errors per stream for implementing auto-escalation on repeated failures.
 * Stage 10.1 - Phase 4: Added degradation level tracking.
 */
class ErrorTracker {
    private int consecutiveSTTErrors = 0;
    private int consecutiveLLMErrors = 0;
    private int consecutiveActionErrors = 0;
    private int consecutiveTTSErrors = 0;
    private int totalErrors = 0;
    private int ttsFallbackCount = 0;
    private DegradationLevel currentLevel = DegradationLevel.NORMAL;
    private boolean hasOfferedEscalation = false;
    private boolean hasEscalated = false;

    synchronized void recordSTTError() {
        consecutiveSTTErrors++;
        totalErrors++;
        updateDegradationLevel();
    }

    synchronized void recordLLMError() {
        consecutiveLLMErrors++;
        totalErrors++;
        updateDegradationLevel();
    }

    synchronized void recordActionError() {
        consecutiveActionErrors++;
        totalErrors++;
        updateDegradationLevel();
    }

    synchronized void recordTTSError() {
        consecutiveTTSErrors++;
        totalErrors++;
        updateDegradationLevel();
    }

    synchronized void recordTTSFallback() {
        ttsFallbackCount++;
        if (currentLevel == DegradationLevel.NORMAL) {
            currentLevel = DegradationLevel.MINOR;
        }
    }

    synchronized void resetConsecutiveErrors() {
        consecutiveSTTErrors = 0;
        consecutiveLLMErrors = 0;
        consecutiveActionErrors = 0;
        consecutiveTTSErrors = 0;
    }

    synchronized int getMaxConsecutiveErrors() {
        return Math.max(
            Math.max(consecutiveSTTErrors, consecutiveLLMErrors),
            Math.max(consecutiveActionErrors, consecutiveTTSErrors)
        );
    }

    /**
     * Updates degradation level based on current error counts.
     * Stage 10.1 - Phase 4: Graceful Degradation
     * <p>
     * Degradation strategy:
     * - CRITICAL: 3+ consecutive errors of any type
     * - STT errors: no special "faster" threshold (all errors treated equally)
     * - MODERATE: 2 consecutive errors (proactive escalation offer)
     * - MINOR: 1 error or TTS fallback active
     */
    private synchronized void updateDegradationLevel() {
        int maxErrors = getMaxConsecutiveErrors();

        // Critical: 3+ consecutive errors of any type
        if (maxErrors >= 3) {
            currentLevel = DegradationLevel.CRITICAL;
        }
        // Moderate: 2 consecutive errors or many total errors
        else if (maxErrors == 2 || totalErrors > 5) {
            currentLevel = DegradationLevel.MODERATE;
        }
        // Minor: Using TTS fallback or 1 error
        else if (ttsFallbackCount > 0 || maxErrors > 0) {
            currentLevel = DegradationLevel.MINOR;
        }
        // Normal: No errors
        else {
            currentLevel = DegradationLevel.NORMAL;
        }
    }

    synchronized DegradationLevel getDegradationLevel() {
        return currentLevel;
    }

    synchronized boolean shouldOfferEscalation() {
        return currentLevel.isAtLeast(DegradationLevel.MODERATE);
    }

    synchronized boolean shouldForceEscalation() {
        return currentLevel == DegradationLevel.CRITICAL;
    }

    synchronized int getTotalErrors() {
        return totalErrors;
    }

    synchronized int getTtsFallbackCount() {
        return ttsFallbackCount;
    }

    synchronized void markEscalated() {
        this.hasEscalated = true;
    }

    synchronized void markOfferedEscalation() {
        this.hasOfferedEscalation = true;
    }

    synchronized boolean isEscalated() {
        return hasEscalated;
    }

    synchronized boolean isOfferedEscalation() {
        return hasOfferedEscalation;
    }
}
