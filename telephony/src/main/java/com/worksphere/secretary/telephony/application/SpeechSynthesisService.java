package com.worksphere.secretary.telephony.application;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.config.ElevenLabsProperties;
import com.worksphere.secretary.telephony.domain.service.TextToSpeechService;
import com.worksphere.secretary.tenant.application.TenantService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Application service for orchestrating speech synthesis operations.
 * Handles tenant voice selection, TTS session lifecycle, and text-to-speech conversion.
 */
@Service
public class SpeechSynthesisService {

    private static final Logger logger = LoggerFactory.getLogger(SpeechSynthesisService.class);

    private final TextToSpeechService textToSpeechService;
    private final TenantService tenantService;
    private final ElevenLabsProperties properties;

    public SpeechSynthesisService(
            TextToSpeechService textToSpeechService,
            TenantService tenantService,
            ElevenLabsProperties properties
    ) {
        this.textToSpeechService = textToSpeechService;
        this.tenantService = tenantService;
        this.properties = properties;
    }

    /**
     * Initializes TTS for a media stream session.
     * Fetches tenant-specific voice configuration and starts the TTS session.
     *
     * @param streamSid Twilio stream SID
     * @param callId    Associated call ID
     * @param tenantId  Tenant ID for voice configuration
     * @return Result indicating success or failure
     */
    @Transactional(readOnly = true)
    public Result<Void> initializeForSession(String streamSid, UUID callId, TenantId tenantId) {
        logger.info("Initializing TTS for session: streamSid={}, callId={}, tenantId={}",
                streamSid, callId, tenantId);

        try {
            // Fetch tenant voice configuration
            String voiceId = tenantService.findById(tenantId)
                    .map(tenant -> {
                        String tenantVoice = tenant.getVoiceId();
                        if (tenantVoice != null && !tenantVoice.isBlank()) {
                            logger.debug("Using tenant-specific voice: {}", tenantVoice);
                            return tenantVoice;
                        } else {
                            logger.debug("Using default voice: {}", properties.defaultVoiceId());
                            return properties.defaultVoiceId();
                        }
                    })
                    .orElseGet(() -> {
                        logger.warn("Tenant not found: {}, using default voice", tenantId);
                        return properties.defaultVoiceId();
                    });

            // Start TTS session
            Result<Void> result = textToSpeechService.startSession(streamSid, callId, voiceId);

            if (result.isSuccess()) {
                logger.info("TTS initialized successfully for session: streamSid={}", streamSid);
            } else {
                logger.error("Failed to initialize TTS for session: streamSid={}, error={}",
                        streamSid, result.getError().orElse("Unknown error"));
            }

            return result;

        } catch (Exception e) {
            logger.error("Error initializing TTS for session: streamSid={}", streamSid, e);
            return Result.failure("Failed to initialize TTS: " + e.getMessage());
        }
    }

    /**
     * Synthesizes text to speech for a media stream session.
     *
     * @param streamSid Twilio stream SID
     * @param text      Text to synthesize
     * @return Result indicating success or failure
     */
    public Result<Void> speak(String streamSid, String text) {
        if (text == null || text.isBlank()) {
            logger.warn("Ignoring empty text for synthesis: streamSid={}", streamSid);
            return Result.success(null);
        }

        logger.debug("Synthesizing text for stream: streamSid={}, textLength={}", streamSid, text.length());

        try {
            Result<Void> result = textToSpeechService.synthesizeSpeech(streamSid, text);

            if (result.isSuccess()) {
                logger.debug("Text synthesis queued successfully: streamSid={}", streamSid);
            } else {
                logger.error("Failed to synthesize text: streamSid={}, error={}",
                        streamSid, result.getError().orElse("Unknown error"));
            }

            return result;

        } catch (Exception e) {
            logger.error("Error synthesizing text: streamSid={}", streamSid, e);
            return Result.failure("Failed to synthesize text: " + e.getMessage());
        }
    }

    /**
     * Finalizes TTS for a media stream session.
     * Stops the TTS session and cleans up resources.
     *
     * @param streamSid Twilio stream SID
     * @return Result indicating success or failure
     */
    @Transactional
    public Result<Void> finalizeForSession(String streamSid) {
        logger.info("Finalizing TTS for session: streamSid={}", streamSid);

        try {
            Result<Void> result = textToSpeechService.stopSession(streamSid);

            if (result.isSuccess()) {
                logger.info("TTS finalized successfully for session: streamSid={}", streamSid);
            } else {
                logger.error("Failed to finalize TTS for session: streamSid={}, error={}",
                        streamSid, result.getError().orElse("Unknown error"));
            }

            return result;

        } catch (Exception e) {
            logger.error("Error finalizing TTS for session: streamSid={}", streamSid, e);
            return Result.failure("Failed to finalize TTS: " + e.getMessage());
        }
    }
}
