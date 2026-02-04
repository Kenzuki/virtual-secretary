package com.worksphere.secretary.telephony.domain.service;

import com.worksphere.secretary.domain.core.Result;

import java.util.UUID;
import java.util.function.Consumer;

/**
 * Domain service interface for Text-to-Speech processing.
 * Provides a strategy pattern for different TTS providers (ElevenLabs, Google, Azure, etc.).
 */
public interface TextToSpeechService {

    /**
     * Starts a new TTS session for the given stream.
     *
     * @param streamSid The Twilio stream SID
     * @param callId    The associated call ID
     * @param voiceId   The voice ID to use for synthesis
     * @return Result indicating success or failure
     */
    Result<Void> startSession(String streamSid, UUID callId, String voiceId);

    /**
     * Synthesizes text to speech and buffers the audio for streaming.
     *
     * @param streamSid The Twilio stream SID
     * @param text      The text to synthesize
     * @return Result indicating success or failure
     */
    Result<Void> synthesizeSpeech(String streamSid, String text);

    /**
     * Stops the TTS session and performs cleanup.
     *
     * @param streamSid The Twilio stream SID
     * @return Result indicating success or failure
     */
    Result<Void> stopSession(String streamSid);

    /**
     * Registers a callback to be invoked when audio is generated.
     *
     * @param streamSid The Twilio stream SID
     * @param callback  The callback to invoke with generated audio chunks
     */
    void onAudioGenerated(String streamSid, Consumer<byte[]> callback);
}
