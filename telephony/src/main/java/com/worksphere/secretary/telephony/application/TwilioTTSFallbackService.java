package com.worksphere.secretary.telephony.application;

import com.worksphere.secretary.domain.core.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Fallback TTS service using Twilio's built-in TTS.
 * <p>
 * Stage 10.1 - Phase 4: Graceful Degradation
 * <p>
 * NOTE: This service is intentionally disabled (not yet implemented).
 * {@link #isAvailable(String)} returns {@code false} and {@link #speak(String, String)}
 * returns a failure result to prevent false confidence in callers.
 * <p>
 * A real implementation would require audio streaming back through the WebSocket
 * (similar to ElevenLabs), which is a separate, larger feature. Using a TwiML
 * {@code <Say>} redirect is not viable here because {@code redirectCall()} terminates
 * the WebSocket stream, breaking the call flow for degradation and timeout cases.
 */
@Service
public class TwilioTTSFallbackService {

    private static final Logger logger = LoggerFactory.getLogger(TwilioTTSFallbackService.class);

    // TODO: Inject actual Twilio client when implementing real TTS
    // private final TwilioClient twilioClient;

    /**
     * Sends text to be spoken using Twilio's built-in TTS.
     * <p>
     * NOT IMPLEMENTED — always returns a failure result.
     * Real implementation requires audio streaming back through the WebSocket,
     * which is a separate, larger feature.
     *
     * @param streamSid Twilio stream SID
     * @param text      Text to synthesize and speak
     * @return always {@code Result.failure} until implemented
     */
    public Result<Void> speak(String streamSid, String text) {
        logger.warn("Twilio TTS fallback is not implemented — streamSid={}", streamSid);
        return Result.failure("Twilio TTS fallback is not implemented");
    }

    /**
     * Checks if Twilio TTS fallback is available.
     * <p>
     * Returns {@code false} until the service is implemented. This prevents
     * callers from attempting the fallback and recording false successes.
     *
     * @param streamSid Stream SID to check
     * @return always {@code false} until implemented
     */
    public boolean isAvailable(String streamSid) {
        return false;
    }
}
