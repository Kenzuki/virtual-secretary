package com.worksphere.secretary.telephony.application;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Exports voice processing metrics to Prometheus via Micrometer.
 * <p>
 * Provides real-time monitoring of:
 * - Average latencies (STT, LLM, TTS, pipeline)
 * - Active call count
 * <p>
 * Metrics are updated every 5 seconds via scheduled task.
 * <p>
 * Stage 10.3: Performance Tuning - Observability
 */
@Slf4j
@Component
public class MetricsExporter {

    private final MeterRegistry meterRegistry;
    private final StreamContextRegistry registry;

    // Atomic holders for gauge values
    private final AtomicDouble avgSTTLatency = new AtomicDouble(0);
    private final AtomicDouble avgLLMLatency = new AtomicDouble(0);
    private final AtomicDouble avgTTSLatency = new AtomicDouble(0);
    private final AtomicDouble avgPipelineLatency = new AtomicDouble(0);
    private final AtomicInteger activeCalls = new AtomicInteger(0);

    public MetricsExporter(MeterRegistry meterRegistry, StreamContextRegistry registry) {
        this.meterRegistry = meterRegistry;
        this.registry = registry;
        registerMetrics();
        log.info("Metrics exporter initialized - metrics will be available at /actuator/prometheus");
    }

    /**
     * Registers Prometheus gauges for voice pipeline metrics.
     */
    private void registerMetrics() {
        Gauge.builder("voice.stt.latency.avg", avgSTTLatency, AtomicDouble::get)
                .description("Average STT latency in milliseconds")
                .baseUnit("ms")
                .register(meterRegistry);

        Gauge.builder("voice.llm.latency.avg", avgLLMLatency, AtomicDouble::get)
                .description("Average LLM latency in milliseconds")
                .baseUnit("ms")
                .register(meterRegistry);

        Gauge.builder("voice.tts.latency.avg", avgTTSLatency, AtomicDouble::get)
                .description("Average TTS latency in milliseconds")
                .baseUnit("ms")
                .register(meterRegistry);

        Gauge.builder("voice.pipeline.latency.avg", avgPipelineLatency, AtomicDouble::get)
                .description("Average end-to-end pipeline latency in milliseconds")
                .baseUnit("ms")
                .register(meterRegistry);

        Gauge.builder("voice.calls.active", activeCalls, AtomicInteger::get)
                .description("Number of active calls with voice processing")
                .register(meterRegistry);

        log.debug("Registered 5 voice processing metrics");
    }

    /**
     * Periodically updates metrics from orchestrator state.
     * Runs every 5 seconds to keep metrics fresh.
     */
    @Scheduled(fixedRateString = "${voice-pipeline.metrics-export-interval-ms:5000}")
    public void updateMetrics() {
        try {
            VoiceProcessingMetrics.Summary summary = VoiceProcessingMetrics.Summary.from(registry.allMetrics());
            int activeCount = registry.size();

            avgSTTLatency.set(summary.averageSTTLatencyMs());
            avgLLMLatency.set(summary.averageLLMLatencyMs());
            avgTTSLatency.set(summary.averageTTSLatencyMs());
            avgPipelineLatency.set(summary.averagePipelineLatencyMs());
            activeCalls.set(activeCount);

            log.trace("Updated metrics: activeCalls={}, avgPipelineLatency={}ms",
                    activeCount, String.format("%.0f", summary.averagePipelineLatencyMs()));
        } catch (Exception e) {
            log.error("Failed to update voice processing metrics", e);
        }
    }

    /**
     * Wrapper for AtomicDouble to hold gauge values.
     */
    private static class AtomicDouble {
        private volatile double value;

        public AtomicDouble(double initialValue) {
            this.value = initialValue;
        }

        public double get() {
            return value;
        }

        public void set(double newValue) {
            this.value = newValue;
        }
    }
}
