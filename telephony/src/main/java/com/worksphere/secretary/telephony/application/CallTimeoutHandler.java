package com.worksphere.secretary.telephony.application;

import com.worksphere.secretary.conversation.application.dto.ConversationResponse;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.domain.event.StreamTerminationRequestedEvent;
import com.worksphere.secretary.telephony.domain.event.TwilioMarkSendRequestedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static com.worksphere.secretary.conversation.domain.model.ConversationAction.END_CONVERSATION;
import static com.worksphere.secretary.conversation.domain.model.ConversationState.GOODBYE;
import static java.util.Collections.emptyMap;

/**
 * Handles silence detection and conversation timeout for active voice streams.
 * Extracted from VoiceProcessingOrchestrator (Code Review #5).
 * <p>
 * Stage 10.1 - Phase 5: Timeout Handling
 */
@Service
public class CallTimeoutHandler {

    private static final Logger logger = LoggerFactory.getLogger(CallTimeoutHandler.class);

    private final StreamContextRegistry registry;
    private final SpeechSynthesisService speechSynthesisService;
    private final TwilioTTSFallbackService twilioTTSFallbackService;
    private final VoicePipelineProperties properties;
    private final ApplicationEventPublisher eventPublisher;
    private final TwilioMarkTracker twilioMarkTracker;

    private final AtomicLong markCounter = new AtomicLong(0);

    public CallTimeoutHandler(
            StreamContextRegistry registry,
            SpeechSynthesisService speechSynthesisService,
            TwilioTTSFallbackService twilioTTSFallbackService,
            VoicePipelineProperties properties,
            ApplicationEventPublisher eventPublisher,
            TwilioMarkTracker twilioMarkTracker
    ) {
        this.registry = registry;
        this.speechSynthesisService = speechSynthesisService;
        this.twilioTTSFallbackService = twilioTTSFallbackService;
        this.properties = properties;
        this.eventPublisher = eventPublisher;
        this.twilioMarkTracker = twilioMarkTracker;
    }

    /**
     * Scheduled task that checks all active streams for silence timeouts.
     * Runs every 10 seconds.
     * <p>
     * Stage 10.1 - Phase 5: Timeout Handling
     */
    @Scheduled(fixedDelay = 10000)
    @Transactional
    public void checkSilenceTimeouts() {
        Instant now = Instant.now();

        List<String> streamsToCleanUp = new ArrayList<>();

        for (Map.Entry<String, StreamContext> entry : registry.entries()) {
            String streamSid = entry.getKey();
            StreamContext ctx = entry.getValue();

            // null sentinel means extended silence was already handled — skip until finalizePipeline() removes the entry
            Instant lastUtterance = ctx.lastUserUtteranceTime.get();
            if (lastUtterance == null) continue;

            try {
                Duration silenceDuration = Duration.between(lastUtterance, now);
                long silenceSeconds = silenceDuration.getSeconds();

                boolean promptSent = ctx.silencePromptSent.get();

                // Check for extended silence (after prompt was sent)
                if (promptSent && silenceSeconds >= properties.silencePromptTimeoutSeconds()) {
                    logger.warn("Extended silence detected for stream {} ({}s), ending call",
                            streamSid, silenceSeconds);

                    handleExtendedSilence(streamSid, ctx.conversationId);

                    streamsToCleanUp.add(streamSid); // defer marking
                }
                // Check for initial silence (before prompt sent)
                else if (!promptSent && silenceSeconds >= properties.userSilenceTimeoutSeconds()) {
                    logger.info("Silence timeout detected for stream {} ({}s), sending prompt",
                            streamSid, silenceSeconds);

                    handleSilenceTimeout(streamSid, ctx.tenantId, ctx.conversationId);
                }

            } catch (Exception e) {
                logger.error("Error checking silence timeout for stream {}", streamSid, e);
            }
        }

        // Mark as handled via null sentinel — full removal happens only in finalizePipeline()
        for (String streamSid : streamsToCleanUp) {
            registry.get(streamSid).ifPresent(ctx -> ctx.lastUserUtteranceTime.set(null));
        }
    }

    /**
     * Handles silence timeout by sending "Are you still there?" prompt.
     * <p>
     * Stage 10.1 - Phase 5: Timeout Handling
     */
    private void handleSilenceTimeout(String streamSid, UUID tenantId, UUID conversationId) {
        logger.info("Handling silence timeout for stream {}", streamSid);

        String silenceMessage = properties.silencePromptMessage();

        // Mark that we've sent the silence prompt
        registry.get(streamSid).ifPresent(ctx -> ctx.silencePromptSent.set(true));

        // Speak silence prompt
        Result<Void> ttsResult = speechSynthesisService.speak(streamSid, silenceMessage);

        if (ttsResult.isFailure()) {
            logger.error("Failed to speak silence prompt: {}",
                    ttsResult.getError().orElse("Unknown error"));

            if (properties.enableFallbackToTwilioTTS()) {
                twilioTTSFallbackService.speak(streamSid, silenceMessage);
            }
        }
    }

    /**
     * Handles extended silence by ending the call gracefully.
     * <p>
     * Stage 10.1 - Phase 5: Timeout Handling
     */
    private Result<ConversationResponse> handleExtendedSilence(String streamSid, UUID conversationId) {
        logger.warn("Handling extended silence for stream {} - ending call", streamSid);

        String goodbyeMessage = properties.extendedSilenceGoodbyeMessage();

        // Speak goodbye message
        Result<Void> ttsResult = speechSynthesisService.speak(streamSid, goodbyeMessage);

        if (ttsResult.isFailure() && properties.enableFallbackToTwilioTTS()) {
            logger.warn("Primary TTS failed for extended silence goodbye, trying fallback");
            twilioTTSFallbackService.speak(streamSid, goodbyeMessage);
        }

        // Wait for TTS completion via mark event (fallback timeout matches configured wait time)
        awaitTTSCompletion(streamSid, properties.goodbyeTTSCompletionWaitMs());

        // Signal call termination
        eventPublisher.publishEvent(new StreamTerminationRequestedEvent(streamSid));

        // Create goodbye response
        ConversationResponse response = ConversationResponse.of(
                conversationId,
                goodbyeMessage,
                END_CONVERSATION,
                GOODBYE,
                false,
                emptyMap(),
                0.0
        );

        logger.info("Extended silence handled for stream {} - call ending", streamSid);
        return Result.success(response);
    }

    /**
     * Sends a mark message to Twilio and waits for it to be played back.
     * Falls back to Thread.sleep() if mark is not received within timeout.
     */
    private void awaitTTSCompletion(String streamSid, long timeoutMs) {
        String markName = streamSid + "-tts-" + markCounter.getAndIncrement();
        twilioMarkTracker.registerMark(markName);
        eventPublisher.publishEvent(new TwilioMarkSendRequestedEvent(streamSid, markName));
        boolean received = twilioMarkTracker.awaitMark(markName, timeoutMs);

        if (received) {
            logger.debug("TTS completion confirmed via mark for stream {}", streamSid);
        } else {
            logger.debug("Mark timeout for stream {}, TTS may still be playing", streamSid);
        }
    }
}
