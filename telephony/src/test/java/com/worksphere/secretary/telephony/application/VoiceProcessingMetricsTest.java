package com.worksphere.secretary.telephony.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class VoiceProcessingMetricsTest {

    private static final String STREAM_SID = "test-stream-sid";
    private static final UUID CALL_ID = UUID.randomUUID();

    private VoiceProcessingMetrics metrics;

    @BeforeEach
    void setUp() {
        metrics = new VoiceProcessingMetrics(STREAM_SID, CALL_ID);
    }

    @Test
    void constructor_shouldInitializeFields() {
        assertThat(metrics.getStreamSid()).isEqualTo(STREAM_SID);
        assertThat(metrics.getCallId()).isEqualTo(CALL_ID);
        assertThat(metrics.getCreatedAt()).isNotNull();
        assertThat(metrics.getSttProcessedCount()).isZero();
        assertThat(metrics.getLlmProcessedCount()).isZero();
        assertThat(metrics.getTtsProcessedCount()).isZero();
        assertThat(metrics.getPipelineCompletedCount()).isZero();
    }

    @Test
    void recordSTTCompleted_shouldUpdateMetrics() throws InterruptedException {
        // Given
        Instant start = Instant.now();
        Thread.sleep(10); // Small delay to ensure measurable latency

        // When
        metrics.recordSTTCompleted(start);

        // Then
        assertThat(metrics.getSttProcessedCount()).isEqualTo(1);
        assertThat(metrics.getTotalSTTLatencyMs()).isGreaterThan(0);
        assertThat(metrics.getAverageSTTLatencyMs()).isGreaterThan(0);
    }

    @Test
    void recordLLMCompleted_shouldUpdateMetrics() throws InterruptedException {
        // Given
        Instant start = Instant.now();
        Thread.sleep(10);

        // When
        metrics.recordLLMCompleted(start);

        // Then
        assertThat(metrics.getLlmProcessedCount()).isEqualTo(1);
        assertThat(metrics.getTotalLLMLatencyMs()).isGreaterThan(0);
        assertThat(metrics.getAverageLLMLatencyMs()).isGreaterThan(0);
    }

    @Test
    void recordTTSStarted_shouldUpdateMetrics() throws InterruptedException {
        // Given
        Instant start = Instant.now();
        Thread.sleep(10);

        // When
        metrics.recordTTSStarted(start);

        // Then
        assertThat(metrics.getTtsProcessedCount()).isEqualTo(1);
        assertThat(metrics.getTotalTTSLatencyMs()).isGreaterThan(0);
        assertThat(metrics.getAverageTTSLatencyMs()).isGreaterThan(0);
    }

    @Test
    void recordPipelineCompleted_shouldUpdateMetricsAndMinMax() throws InterruptedException {
        // Given
        Instant start1 = Instant.now();
        Thread.sleep(10);

        // When - First completion
        metrics.recordPipelineCompleted(start1);

        // Then
        assertThat(metrics.getPipelineCompletedCount()).isEqualTo(1);
        assertThat(metrics.getTotalPipelineLatencyMs()).isGreaterThan(0);
        assertThat(metrics.getAveragePipelineLatencyMs()).isGreaterThan(0);
        assertThat(metrics.getMinPipelineLatencyMs()).isGreaterThan(0);
        assertThat(metrics.getMaxPipelineLatencyMs()).isGreaterThan(0);

        long firstLatency = metrics.getTotalPipelineLatencyMs();

        // When - Second completion with longer latency
        Instant start2 = Instant.now();
        Thread.sleep(20);
        metrics.recordPipelineCompleted(start2);

        // Then
        assertThat(metrics.getPipelineCompletedCount()).isEqualTo(2);
        assertThat(metrics.getTotalPipelineLatencyMs()).isGreaterThan(firstLatency);
        assertThat(metrics.getMaxPipelineLatencyMs()).isGreaterThan(metrics.getMinPipelineLatencyMs());
    }

    @Test
    void averageMetrics_shouldReturnZero_whenNoSamples() {
        assertThat(metrics.getAverageSTTLatencyMs()).isZero();
        assertThat(metrics.getAverageLLMLatencyMs()).isZero();
        assertThat(metrics.getAverageTTSLatencyMs()).isZero();
        assertThat(metrics.getAveragePipelineLatencyMs()).isZero();
    }

    @Test
    void averageMetrics_shouldCalculateCorrectly_withMultipleSamples() throws InterruptedException {
        // Given - Record multiple STT completions
        for (int i = 0; i < 3; i++) {
            Instant start = Instant.now();
            Thread.sleep(10);
            metrics.recordSTTCompleted(start);
        }

        // When
        double average = metrics.getAverageSTTLatencyMs();

        // Then
        assertThat(metrics.getSttProcessedCount()).isEqualTo(3);
        assertThat(average).isEqualTo(metrics.getTotalSTTLatencyMs() / 3.0);
        assertThat(average).isGreaterThan(0);
    }

    @Test
    void getSummary_shouldReturnFormattedString() throws InterruptedException {
        // Given
        Instant start = Instant.now();
        Thread.sleep(10);

        metrics.recordSTTCompleted(start);
        metrics.recordLLMCompleted(start);
        metrics.recordTTSStarted(start);
        metrics.recordPipelineCompleted(start);

        // When
        String summary = metrics.getSummary();

        // Then
        assertThat(summary).contains("Pipeline");
        assertThat(summary).contains("completed=1");
        assertThat(summary).contains("STT");
        assertThat(summary).contains("LLM");
        assertThat(summary).contains("TTS");
        assertThat(summary).contains("avg");
        assertThat(summary).contains("min");
        assertThat(summary).contains("max");
    }

    @Test
    void toString_shouldContainAllRelevantInformation() throws InterruptedException {
        // Given
        Instant start = Instant.now();
        Thread.sleep(10);
        metrics.recordPipelineCompleted(start);

        // When
        String toString = metrics.toString();

        // Then
        assertThat(toString).contains("VoiceProcessingMetrics");
        assertThat(toString).contains(STREAM_SID);
        assertThat(toString).contains(CALL_ID.toString());
        assertThat(toString).contains("Pipeline");
    }

    @Test
    void minMaxTracking_shouldHandleEdgeCases() {
        // When - No pipeline completions
        long minBefore = metrics.getMinPipelineLatencyMs();
        long maxBefore = metrics.getMaxPipelineLatencyMs();

        // Then
        assertThat(minBefore).isZero(); // Returns 0 when no samples
        assertThat(maxBefore).isZero();
    }
}
