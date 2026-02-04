package com.worksphere.secretary.telephony.application;

import com.worksphere.secretary.conversation.application.dto.ConversationResponse;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.domain.event.TranscriptFinalized;
import com.worksphere.secretary.telephony.domain.event.TranscriptSegmentReceived;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;

/**
 * Event listener that bridges STT events to the voice processing pipeline.
 * <p>
 * Listens for:
 * - {@link TranscriptSegmentReceived} - interim and final transcript segments from STT
 * - {@link TranscriptFinalized} - complete transcript when call ends
 * <p>
 * For final segments, triggers the full voice pipeline:
 * STT → LLM → TTS
 * <p>
 * Stage 8.3: Voice Pipeline Event Integration
 */
@Component
public class VoicePipelineEventListener {

    private static final Logger logger = LoggerFactory.getLogger(VoicePipelineEventListener.class);

    private final VoiceProcessingOrchestrator orchestrator;

    // Track last processed segment per stream to avoid duplicates
    private final ConcurrentHashMap<String, String> lastProcessedTranscript = new ConcurrentHashMap<>();

    public VoicePipelineEventListener(VoiceProcessingOrchestrator orchestrator) {
        this.orchestrator = orchestrator;
    }

    /**
     * Handles transcript segment received events.
     * Only processes final segments to avoid partial transcripts.
     *
     * @param event The transcript segment event
     */
    @EventListener
    @Async
    public void onTranscriptSegmentReceived(TranscriptSegmentReceived event) {
        String streamSid = event.getStreamSessionId();
        MDC.put("streamSid", streamSid);
        MDC.put("callId", event.getCallId().toString());

        try {
            // Only process final segments
            if (!event.isFinal()) {
                logger.trace("Skipping interim transcript segment for stream {}: '{}'",
                        streamSid, event.getText());
                return;
            }

            logger.debug("Received final transcript segment for stream {}: '{}' (confidence: {})",
                    streamSid, event.getText(), event.getConfidence());

            // Check for duplicate (STT services sometimes send duplicates)
            String lastTranscript = lastProcessedTranscript.get(streamSid);
            if (event.getText().equals(lastTranscript)) {
                logger.debug("Skipping duplicate transcript for stream {}", streamSid);
                return;
            }

            // Update last processed
            lastProcessedTranscript.put(streamSid, event.getText());

            // Process through voice pipeline
            Result<ConversationResponse> result = orchestrator.processTranscript(
                    streamSid,
                    event.getText(),
                    event.getConfidence()
            );

            if (result.isFailure()) {
                logger.error("Voice pipeline processing failed for stream {}: {}",
                        streamSid, result.getError().orElse("Unknown error"));
            } else {
                ConversationResponse response = result.getValue().orElseThrow();
                logger.info("Voice pipeline processed successfully for stream {}: action={}, state={}",
                        streamSid, response.action(), response.currentState());
            }

        } catch (Exception e) {
            logger.error("Error handling transcript segment for stream {}", streamSid, e);
        } finally {
            MDC.clear();
        }
    }

    /**
     * Handles transcript finalized events when a call ends.
     * This is the final opportunity to process any remaining transcript.
     *
     * @param event The transcript finalized event
     */
    @EventListener
    public void onTranscriptFinalized(TranscriptFinalized event) {
        String streamSid = event.getStreamSessionId();
        MDC.put("streamSid", streamSid);
        MDC.put("callId", event.getCallId().toString());

        try {
            logger.info("Transcript finalized for stream {}: length={} chars, confidence={}",
                    streamSid, event.getFullTranscript().length(), event.getAverageConfidence());

            // Clean up tracking
            lastProcessedTranscript.remove(streamSid);

            logger.debug("Cleaned up transcript tracking for stream {}", streamSid);

        } catch (Exception e) {
            logger.error("Error handling transcript finalized for stream {}", streamSid, e);
        } finally {
            MDC.clear();
        }
    }

    /**
     * Gets the last processed transcript for a stream (for testing/debugging).
     *
     * @param streamSid Stream SID
     * @return Last processed transcript or null
     */
    public String getLastProcessedTranscript(String streamSid) {
        return lastProcessedTranscript.get(streamSid);
    }

    /**
     * Clears tracking for a stream (for testing/cleanup).
     *
     * @param streamSid Stream SID
     */
    public void clearTracking(String streamSid) {
        lastProcessedTranscript.remove(streamSid);
    }
}
