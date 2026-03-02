package com.worksphere.secretary.telephony.application;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/** Bundles all mutable per-stream state into one value so a single map.remove() is atomic. */
final class StreamContext {
    final UUID conversationId;
    final UUID tenantId;
    final VoiceProcessingMetrics metrics;
    final ErrorTracker errorTracker;
    final AtomicReference<Instant> lastUserUtteranceTime;
    final AtomicBoolean silencePromptSent;

    StreamContext(UUID conversationId, UUID tenantId, VoiceProcessingMetrics metrics) {
        this.conversationId = conversationId;
        this.tenantId = tenantId;
        this.metrics = metrics;
        this.errorTracker = new ErrorTracker();
        this.lastUserUtteranceTime = new AtomicReference<>(Instant.now());
        this.silencePromptSent = new AtomicBoolean(false);
    }
}
