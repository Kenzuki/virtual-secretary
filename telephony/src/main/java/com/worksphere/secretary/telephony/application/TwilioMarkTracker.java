package com.worksphere.secretary.telephony.application;

import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Tracks pending Twilio mark futures for TTS completion detection.
 * <p>
 * Extracted from MediaStreamService to break the circular dependency between
 * VoiceProcessingOrchestrator → MediaStreamService.
 * <p>
 * VoiceProcessingOrchestrator registers marks and awaits them here directly.
 * MediaStreamService resolves marks when Twilio sends mark acknowledgement events.
 */
@Component
public class TwilioMarkTracker {

    private final ConcurrentHashMap<String, CompletableFuture<Void>> pendingMarks = new ConcurrentHashMap<>();

    public void registerMark(String markName) {
        pendingMarks.put(markName, new CompletableFuture<>());
    }

    public void resolveMark(String markName) {
        CompletableFuture<Void> future = pendingMarks.remove(markName);
        if (future != null) {
            future.complete(null);
        }
    }

    public boolean awaitMark(String markName, long timeoutMs) {
        CompletableFuture<Void> future = pendingMarks.remove(markName); // atomic remove eliminates TOCTOU
        if (future == null) {
            return false;
        }
        try {
            future.get(timeoutMs, TimeUnit.MILLISECONDS);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Called by MediaStreamService.handleStop() to clean up stale futures for a stream. */
    public void cleanupForStream(String streamSid) {
        pendingMarks.keySet().removeIf(k -> k.startsWith(streamSid + "-"));
    }
}
