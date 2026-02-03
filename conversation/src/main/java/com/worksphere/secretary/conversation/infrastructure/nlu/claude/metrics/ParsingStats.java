package com.worksphere.secretary.conversation.infrastructure.nlu.claude.metrics;

import org.jspecify.annotations.NonNull;

/**
 * Immutable snapshot of parsing statistics.
 *
 * @param totalParses         total number of parsing attempts
 * @param enhancedSuccess     number of successful enhanced format parses
 * @param legacySuccess       number of successful legacy format parses
 * @param partialSuccess      number of successful partial extractions
 * @param fallbackUsed        number of times complete fallback was used
 * @param enhancedSuccessRate ratio of enhanced successes to total parses
 */
public record ParsingStats(
    long totalParses,
    long enhancedSuccess,
    long legacySuccess,
    long partialSuccess,
    long fallbackUsed,
    double enhancedSuccessRate
) {
    /**
     * Gets the percentage of enhanced parsing success (0-100).
     *
     * @return percentage value
     */
    public double enhancedSuccessPercentage() {
        return enhancedSuccessRate * 100.0;
    }

    /**
     * Checks if parsing is healthy (>90% enhanced success or >95% non-fallback).
     *
     * @return true if parsing metrics are healthy
     */
    public boolean isHealthy() {
        if (totalParses == 0) {
            return true; // No data yet
        }

        // Healthy if >90% enhanced or >95% non-fallback
        boolean highEnhancedRate = enhancedSuccessRate > 0.90;
        double fallbackRate = (double) fallbackUsed / totalParses;
        boolean lowFallbackRate = fallbackRate < 0.05;

        return highEnhancedRate || lowFallbackRate;
    }

    @Override
    public @NonNull String toString() {
        return String.format(
            "ParsingStats[total=%d, enhanced=%d(%.1f%%), legacy=%d, partial=%d, fallback=%d, healthy=%s]",
            totalParses, enhancedSuccess, enhancedSuccessPercentage(),
            legacySuccess, partialSuccess, fallbackUsed, isHealthy()
        );
    }
}
