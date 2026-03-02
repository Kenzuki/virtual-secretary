package com.worksphere.secretary.telephony.application;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Owns the per-stream state map for the voice processing pipeline.
 * Extracted from VoiceProcessingOrchestrator to reduce its responsibilities.
 */
@Component
public class StreamContextRegistry {

    private final ConcurrentHashMap<String, StreamContext> streams = new ConcurrentHashMap<>();

    void register(String streamSid, StreamContext ctx) {
        streams.put(streamSid, ctx);
    }

    Optional<StreamContext> remove(String streamSid) {
        return Optional.ofNullable(streams.remove(streamSid));
    }

    Optional<StreamContext> get(String streamSid) {
        return Optional.ofNullable(streams.get(streamSid));
    }

    Set<Map.Entry<String, StreamContext>> entries() {
        return streams.entrySet();
    }

    int size() {
        return streams.size();
    }

    List<VoiceProcessingMetrics> allMetrics() {
        return streams.values().stream()
                .map(ctx -> ctx.metrics)
                .collect(Collectors.toList());
    }
}
