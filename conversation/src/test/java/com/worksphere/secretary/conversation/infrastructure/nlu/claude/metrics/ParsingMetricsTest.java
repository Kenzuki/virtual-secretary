package com.worksphere.secretary.conversation.infrastructure.nlu.claude.metrics;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ParsingMetricsTest {

    private ParsingMetrics metrics;

    @BeforeEach
    void setUp() {
        metrics = new ParsingMetrics();
    }

    @Test
    void initialStats_shouldBeZero() {
        ParsingStats stats = metrics.getStats();

        assertThat(stats.totalParses()).isZero();
        assertThat(stats.enhancedSuccess()).isZero();
        assertThat(stats.legacySuccess()).isZero();
        assertThat(stats.partialSuccess()).isZero();
        assertThat(stats.fallbackUsed()).isZero();
        assertThat(stats.enhancedSuccessRate()).isZero();
    }

    @Test
    void recordEnhancedSuccess_shouldIncrementCounters() {
        metrics.recordEnhancedSuccess();

        ParsingStats stats = metrics.getStats();
        assertThat(stats.totalParses()).isEqualTo(1);
        assertThat(stats.enhancedSuccess()).isEqualTo(1);
        assertThat(stats.enhancedSuccessRate()).isEqualTo(1.0);
    }

    @Test
    void recordLegacySuccess_shouldIncrementCounters() {
        metrics.recordLegacySuccess();

        ParsingStats stats = metrics.getStats();
        assertThat(stats.totalParses()).isEqualTo(1);
        assertThat(stats.legacySuccess()).isEqualTo(1);
        assertThat(stats.enhancedSuccessRate()).isZero();
    }

    @Test
    void recordPartialSuccess_shouldIncrementCounters() {
        metrics.recordPartialSuccess();

        ParsingStats stats = metrics.getStats();
        assertThat(stats.totalParses()).isEqualTo(1);
        assertThat(stats.partialSuccess()).isEqualTo(1);
    }

    @Test
    void recordFallback_shouldIncrementCounters() {
        metrics.recordFallback();

        ParsingStats stats = metrics.getStats();
        assertThat(stats.totalParses()).isEqualTo(1);
        assertThat(stats.fallbackUsed()).isEqualTo(1);
    }

    @Test
    void mixedRecording_shouldCalculateCorrectStats() {
        // Record 7 enhanced, 2 legacy, 1 partial, 0 fallback = 10 total
        for (int i = 0; i < 7; i++) {
            metrics.recordEnhancedSuccess();
        }
        metrics.recordLegacySuccess();
        metrics.recordLegacySuccess();
        metrics.recordPartialSuccess();

        ParsingStats stats = metrics.getStats();
        assertThat(stats.totalParses()).isEqualTo(10);
        assertThat(stats.enhancedSuccess()).isEqualTo(7);
        assertThat(stats.legacySuccess()).isEqualTo(2);
        assertThat(stats.partialSuccess()).isEqualTo(1);
        assertThat(stats.fallbackUsed()).isZero();
        assertThat(stats.enhancedSuccessRate()).isEqualTo(0.7);
    }

    @Test
    void reset_shouldClearAllMetrics() {
        metrics.recordEnhancedSuccess();
        metrics.recordLegacySuccess();
        metrics.recordFallback();

        metrics.reset();

        ParsingStats stats = metrics.getStats();
        assertThat(stats.totalParses()).isZero();
        assertThat(stats.enhancedSuccess()).isZero();
        assertThat(stats.legacySuccess()).isZero();
        assertThat(stats.partialSuccess()).isZero();
        assertThat(stats.fallbackUsed()).isZero();
    }

    @Test
    void enhancedSuccessRate_shouldHandleZeroTotal() {
        ParsingStats stats = metrics.getStats();
        assertThat(stats.enhancedSuccessRate()).isZero();
    }

    @Test
    void enhancedSuccessRate_shouldCalculatePercentage() {
        // 9 enhanced out of 10 total = 90%
        for (int i = 0; i < 9; i++) {
            metrics.recordEnhancedSuccess();
        }
        metrics.recordLegacySuccess();

        ParsingStats stats = metrics.getStats();
        assertThat(stats.enhancedSuccessRate()).isEqualTo(0.9);
        assertThat(stats.enhancedSuccessPercentage()).isEqualTo(90.0);
    }
}
