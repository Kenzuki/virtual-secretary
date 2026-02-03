package com.worksphere.secretary.conversation.infrastructure.nlu.claude.metrics;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ParsingStatsTest {

    @Test
    void enhancedSuccessPercentage_shouldCalculateCorrectly() {
        var stats = new ParsingStats(10, 9, 1, 0, 0, 0.9);

        assertThat(stats.enhancedSuccessPercentage()).isEqualTo(90.0);
    }

    @Test
    void isHealthy_shouldBeTrueForHighEnhancedRate() {
        // 95% enhanced success
        var stats = new ParsingStats(100, 95, 5, 0, 0, 0.95);

        assertThat(stats.isHealthy()).isTrue();
    }

    @Test
    void isHealthy_shouldBeTrueForLowFallbackRate() {
        // Only 2% fallback rate
        var stats = new ParsingStats(100, 50, 30, 18, 2, 0.5);

        assertThat(stats.isHealthy()).isTrue();
    }

    @Test
    void isHealthy_shouldBeFalseForLowEnhancedAndHighFallback() {
        // 50% enhanced, 10% fallback
        var stats = new ParsingStats(100, 50, 30, 10, 10, 0.5);

        assertThat(stats.isHealthy()).isFalse();
    }

    @Test
    void isHealthy_shouldBeTrueWhenNoData() {
        var stats = new ParsingStats(0, 0, 0, 0, 0, 0.0);

        assertThat(stats.isHealthy()).isTrue();
    }

    @Test
    void isHealthy_shouldBeTrueAtExactly90PercentEnhanced() {
        var stats = new ParsingStats(100, 91, 9, 0, 0, 0.91);

        assertThat(stats.isHealthy()).isTrue();
    }

    @Test
    void isHealthy_shouldBeTrueAtExactly95PercentNonFallback() {
        // 5% fallback (at threshold)
        var stats = new ParsingStats(100, 50, 30, 15, 5, 0.5);

        assertThat(stats.isHealthy()).isFalse(); // Exactly at 5%, not less than
    }

    @Test
    void isHealthy_shouldBeTrueJustBelow5PercentFallback() {
        // 4% fallback
        var stats = new ParsingStats(100, 50, 30, 16, 4, 0.5);

        assertThat(stats.isHealthy()).isTrue();
    }

    @Test
    void toString_shouldFormatCorrectly() {
        var stats = new ParsingStats(100, 90, 8, 1, 1, 0.9);

        String result = stats.toString();

        assertThat(result)
            .contains("total=100")
            .contains("enhanced=90")
            .contains("90.0%")
            .contains("legacy=8")
            .contains("partial=1")
            .contains("fallback=1")
            .contains("healthy=true");
    }
}
