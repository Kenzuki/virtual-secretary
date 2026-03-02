package com.worksphere.secretary.telephony.infrastructure.piper;

import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.application.AudioBufferManager;
import com.worksphere.secretary.telephony.domain.model.AudioChunk;
import com.worksphere.secretary.telephony.domain.service.TextToSpeechService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Piper TTS implementation of TextToSpeechService.
 * Uses REST-based synthesis (no WebSocket/streaming) with WAV-to-mulaw conversion.
 * <p>
 * Piper returns entire audio at once, so the result is split into ~160-byte chunks
 * (20ms at 8kHz mu-law) for smooth Twilio playback.
 */
public class PiperTextToSpeechService implements TextToSpeechService {

    private static final Logger logger = LoggerFactory.getLogger(PiperTextToSpeechService.class);

    /**
     * 20ms of mu-law audio at 8kHz = 160 bytes per frame.
     */
    static final int MULAW_CHUNK_SIZE = 160;

    private final PiperRestClient piperRestClient;
    private final AudioBufferManager audioBufferManager;
    private final AudioFormatConverter audioFormatConverter;

    private final ConcurrentHashMap<String, SessionInfo> sessions = new ConcurrentHashMap<>();

    public PiperTextToSpeechService(
            PiperRestClient piperRestClient,
            AudioBufferManager audioBufferManager,
            AudioFormatConverter audioFormatConverter
    ) {
        this.piperRestClient = piperRestClient;
        this.audioBufferManager = audioBufferManager;
        this.audioFormatConverter = audioFormatConverter;
    }

    @Override
    public Result<Void> startSession(String streamSid, UUID callId, String voiceId) {
        logger.info("Starting Piper TTS session: streamSid={}, callId={}, voiceId={}",
                streamSid, callId, voiceId);

        sessions.put(streamSid, new SessionInfo(voiceId, new AtomicLong(0)));
        return Result.success(null);
    }

    @Override
    public Result<Void> synthesizeSpeech(String streamSid, String text) {
        SessionInfo session = sessions.get(streamSid);
        if (session == null) {
            return Result.failure("No active Piper TTS session for stream: " + streamSid);
        }

        logger.debug("Synthesizing with Piper: streamSid={}, textLength={}", streamSid, text.length());

        try {
            // Call Piper REST API to get WAV audio
            byte[] wavBytes = piperRestClient.synthesize(text, session.voiceId());

            // Convert WAV to mu-law 8kHz
            byte[] mulawBytes = audioFormatConverter.wavToMulaw(wavBytes);

            // Split into chunks and buffer for Twilio playback
            // Flag is set before buffering to close the race window in MediaStreamService.handleMedia()
            audioBufferManager.markSpeakingStart(streamSid);
            try {
                bufferMulawChunks(streamSid, mulawBytes, session.sequenceCounter());
            } finally {
                audioBufferManager.markSpeakingEnd(streamSid);
            }

            logger.debug("Piper synthesis complete: streamSid={}, mulawBytes={}", streamSid, mulawBytes.length);
            return Result.success(null);

        } catch (Exception e) {
            logger.error("Piper TTS synthesis failed: streamSid={}", streamSid, e);
            return Result.failure("Piper TTS synthesis failed: " + e.getMessage());
        }
    }

    @Override
    public Result<Void> stopSession(String streamSid) {
        logger.info("Stopping Piper TTS session: streamSid={}", streamSid);
        sessions.remove(streamSid);
        return Result.success(null);
    }

    @Override
    public void onAudioGenerated(String streamSid, Consumer<byte[]> callback) {
        // No-op: Piper is REST-based, no streaming callbacks.
        // Audio is buffered directly via AudioBufferManager in synthesizeSpeech().
    }

    /**
     * Splits mu-law audio into 160-byte chunks (20ms frames) and buffers them.
     */
    private void bufferMulawChunks(String streamSid, byte[] mulawBytes, AtomicLong sequenceCounter) {
        int offset = 0;
        while (offset < mulawBytes.length) {
            int chunkSize = Math.min(MULAW_CHUNK_SIZE, mulawBytes.length - offset);
            byte[] chunkData = new byte[chunkSize];
            System.arraycopy(mulawBytes, offset, chunkData, 0, chunkSize);

            AudioChunk chunk = new AudioChunk(
                    streamSid,
                    sequenceCounter.incrementAndGet(),
                    chunkData,
                    Instant.now()
            );

            audioBufferManager.bufferOutgoing(chunk);
            offset += chunkSize;
        }

        logger.debug("Buffered {} mu-law chunks for stream: {}",
                (mulawBytes.length + MULAW_CHUNK_SIZE - 1) / MULAW_CHUNK_SIZE, streamSid);
    }

    private record SessionInfo(String voiceId, AtomicLong sequenceCounter) {
    }
}
