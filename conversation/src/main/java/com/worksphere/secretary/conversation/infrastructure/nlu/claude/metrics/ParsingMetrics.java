package com.worksphere.secretary.conversation.infrastructure.nlu.claude.metrics;

import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Metrics tracking for Claude response parsing.
 * <p>
 * Tracks the success rates of different parsing strategies:
 * <ul>
 *   <li>Enhanced parsing - new format with all fields</li>
 *   <li>Legacy parsing - old format (backward compatibility)</li>
 *   <li>Partial extraction - regex-based fallback</li>
 *   <li>Complete fallback - last resort default response</li>
 * </ul>
 * <p>
 * Thread-safe using atomic counters.
 */
@Component
public class ParsingMetrics {

    private final AtomicLong totalParses = new AtomicLong(0);
    private final AtomicLong enhancedSuccess = new AtomicLong(0);
    private final AtomicLong legacySuccess = new AtomicLong(0);
    private final AtomicLong partialSuccess = new AtomicLong(0);
    private final AtomicLong fallbackUsed = new AtomicLong(0);

    /**
     * Records a successful parse using the enhanced format.
     */
    public void recordEnhancedSuccess() {
        totalParses.incrementAndGet();
        enhancedSuccess.incrementAndGet();
    }

    /**
     * Records a successful parse using the legacy format.
     */
    public void recordLegacySuccess() {
        totalParses.incrementAndGet();
        legacySuccess.incrementAndGet();
    }

    /**
     * Records a successful partial extraction using regex.
     */
    public void recordPartialSuccess() {
        totalParses.incrementAndGet();
        partialSuccess.incrementAndGet();
    }

    /**
     * Records use of the complete fallback (no parsing succeeded).
     */
    public void recordFallback() {
        totalParses.incrementAndGet();
        fallbackUsed.incrementAndGet();
    }

    /**
     * Gets current parsing statistics.
     *
     * @return statistics snapshot
     */
    public ParsingStats getStats() {
        long total = totalParses.get();
        return new ParsingStats(
            total,
            enhancedSuccess.get(),
            legacySuccess.get(),
            partialSuccess.get(),
            fallbackUsed.get(),
            total > 0 ? (double) enhancedSuccess.get() / total : 0.0
        );
    }

    /**
     * Resets all metrics to zero.
     * Useful for testing or clearing statistics.
     */
    public void reset() {
        totalParses.set(0);
        enhancedSuccess.set(0);
        legacySuccess.set(0);
        partialSuccess.set(0);
        fallbackUsed.set(0);
    }
}
