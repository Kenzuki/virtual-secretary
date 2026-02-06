package com.worksphere.secretary.telephony.application;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Tracks latency metrics for the voice processing pipeline.
 * <p>
 * Measures timing for each stage:
 * - STT (Speech-to-Text) processing
 * - LLM (Language Model) processing
 * - TTS (Text-to-Speech) synthesis
 * - Total end-to-end latency
 * <p>
 * Stage 8.3: Voice Pipeline - Latency Monitoring
 */
public class VoiceProcessingMetrics {

    private final String streamSid;
    private final UUID callId;
    private final Instant createdAt;

    // Latency tracking
    private final AtomicLong totalSTTLatencyMs = new AtomicLong(0);
    private final AtomicLong totalLLMLatencyMs = new AtomicLong(0);
    private final AtomicLong totalTTSLatencyMs = new AtomicLong(0);
    private final AtomicLong totalPipelineLatencyMs = new AtomicLong(0);

    // Counters
    private final AtomicInteger sttProcessedCount = new AtomicInteger(0);
    private final AtomicInteger llmProcessedCount = new AtomicInteger(0);
    private final AtomicInteger ttsProcessedCount = new AtomicInteger(0);
    private final AtomicInteger pipelineCompletedCount = new AtomicInteger(0);

    // Min/Max tracking
    private volatile long minPipelineLatencyMs = Long.MAX_VALUE;
    private volatile long maxPipelineLatencyMs = 0;

    public VoiceProcessingMetrics(String streamSid, UUID callId) {
        this.streamSid = streamSid;
        this.callId = callId;
        this.createdAt = Instant.now();
    }

    /**
     * Records STT processing completion.
     *
     * @param startTime When STT processing started
     */
    public void recordSTTCompleted(Instant startTime) {
        long latencyMs = Duration.between(startTime, Instant.now()).toMillis();
        totalSTTLatencyMs.addAndGet(latencyMs);
        sttProcessedCount.incrementAndGet();
    }

    /**
     * Records LLM processing completion.
     *
     * @param startTime When LLM processing started
     */
    public void recordLLMCompleted(Instant startTime) {
        long latencyMs = Duration.between(startTime, Instant.now()).toMillis();
        totalLLMLatencyMs.addAndGet(latencyMs);
        llmProcessedCount.incrementAndGet();
    }

    /**
     * Records TTS processing started.
     *
     * @param startTime When TTS processing started
     */
    public void recordTTSStarted(Instant startTime) {
        long latencyMs = Duration.between(startTime, Instant.now()).toMillis();
        totalTTSLatencyMs.addAndGet(latencyMs);
        ttsProcessedCount.incrementAndGet();
    }

    /**
     * Records full pipeline completion.
     *
     * @param startTime When pipeline processing started
     */
    public void recordPipelineCompleted(Instant startTime) {
        long latencyMs = Duration.between(startTime, Instant.now()).toMillis();
        totalPipelineLatencyMs.addAndGet(latencyMs);
        pipelineCompletedCount.incrementAndGet();

        // Update min/max
        updateMinMax(latencyMs);
    }

    private synchronized void updateMinMax(long latencyMs) {
        if (latencyMs < minPipelineLatencyMs) {
            minPipelineLatencyMs = latencyMs;
        }
        if (latencyMs > maxPipelineLatencyMs) {
            maxPipelineLatencyMs = latencyMs;
        }
    }

    // Getters

    public String getStreamSid() {
        return streamSid;
    }

    public UUID getCallId() {
        return callId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public long getTotalSTTLatencyMs() {
        return totalSTTLatencyMs.get();
    }

    public long getTotalLLMLatencyMs() {
        return totalLLMLatencyMs.get();
    }

    public long getTotalTTSLatencyMs() {
        return totalTTSLatencyMs.get();
    }

    public long getTotalPipelineLatencyMs() {
        return totalPipelineLatencyMs.get();
    }

    public int getSttProcessedCount() {
        return sttProcessedCount.get();
    }

    public int getLlmProcessedCount() {
        return llmProcessedCount.get();
    }

    public int getTtsProcessedCount() {
        return ttsProcessedCount.get();
    }

    public int getPipelineCompletedCount() {
        return pipelineCompletedCount.get();
    }

    public long getMinPipelineLatencyMs() {
        return minPipelineLatencyMs == Long.MAX_VALUE ? 0 : minPipelineLatencyMs;
    }

    public long getMaxPipelineLatencyMs() {
        return maxPipelineLatencyMs;
    }

    // Calculated metrics

    /**
     * Gets average STT latency.
     *
     * @return Average latency in milliseconds, or 0 if no samples
     */
    public double getAverageSTTLatencyMs() {
        int count = sttProcessedCount.get();
        return count > 0 ? (double) totalSTTLatencyMs.get() / count : 0.0;
    }

    /**
     * Gets average LLM latency.
     *
     * @return Average latency in milliseconds, or 0 if no samples
     */
    public double getAverageLLMLatencyMs() {
        int count = llmProcessedCount.get();
        return count > 0 ? (double) totalLLMLatencyMs.get() / count : 0.0;
    }

    /**
     * Gets average TTS latency.
     *
     * @return Average latency in milliseconds, or 0 if no samples
     */
    public double getAverageTTSLatencyMs() {
        int count = ttsProcessedCount.get();
        return count > 0 ? (double) totalTTSLatencyMs.get() / count : 0.0;
    }

    /**
     * Gets average end-to-end pipeline latency.
     *
     * @return Average latency in milliseconds, or 0 if no samples
     */
    public double getAveragePipelineLatencyMs() {
        int count = pipelineCompletedCount.get();
        return count > 0 ? (double) totalPipelineLatencyMs.get() / count : 0.0;
    }

    /**
     * Gets a human-readable summary of the metrics.
     *
     * @return Summary string
     */
    public String getSummary() {
        return String.format(
                "Pipeline[completed=%d, avgLatency=%.0fms, min=%dms, max=%dms] " +
                "STT[count=%d, avg=%.0fms] " +
                "LLM[count=%d, avg=%.0fms] " +
                "TTS[count=%d, avg=%.0fms]",
                pipelineCompletedCount.get(),
                getAveragePipelineLatencyMs(),
                getMinPipelineLatencyMs(),
                getMaxPipelineLatencyMs(),
                sttProcessedCount.get(),
                getAverageSTTLatencyMs(),
                llmProcessedCount.get(),
                getAverageLLMLatencyMs(),
                ttsProcessedCount.get(),
                getAverageTTSLatencyMs()
        );
    }

    @Override
    public String toString() {
        return "VoiceProcessingMetrics{" +
                "streamSid='" + streamSid + '\'' +
                ", callId=" + callId +
                ", " + getSummary() +
                '}';
    }

    /**
     * Summary record for aggregating metrics across multiple calls.
     * Used for Prometheus metrics export (Etap 10.3).
     */
    public record Summary(
            double averageSTTLatencyMs,
            double averageLLMLatencyMs,
            double averageTTSLatencyMs,
            double averagePipelineLatencyMs,
            int totalCalls
    ) {
        public static Summary from(List<VoiceProcessingMetrics> metrics) {
            if (metrics.isEmpty()) {
                return new Summary(0, 0, 0, 0, 0);
            }
            return new Summary(
                    metrics.stream().mapToDouble(VoiceProcessingMetrics::getAverageSTTLatencyMs).average().orElse(0),
                    metrics.stream().mapToDouble(VoiceProcessingMetrics::getAverageLLMLatencyMs).average().orElse(0),
                    metrics.stream().mapToDouble(VoiceProcessingMetrics::getAverageTTSLatencyMs).average().orElse(0),
                    metrics.stream().mapToDouble(VoiceProcessingMetrics::getAveragePipelineLatencyMs).average().orElse(0),
                    metrics.size()
            );
        }
    }
}
