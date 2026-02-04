package com.worksphere.secretary.telephony.domain.service;

import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.domain.model.AudioChunk;
import com.worksphere.secretary.telephony.domain.model.TranscriptSegment;

import java.util.UUID;
import java.util.function.Consumer;

/**
 * Domain service interface for Speech-to-Text processing.
 * Provides a strategy pattern for different STT providers (Deepgram, Google, Azure, etc.).
 */
public interface SpeechToTextService {

    /**
     * Starts a new STT session for the given stream.
     *
     * @param streamSid The Twilio stream SID
     * @param callId    The associated call ID
     * @return Result indicating success or failure
     */
    Result<Void> startSession(String streamSid, UUID callId);

    /**
     * Processes an audio chunk and sends it to the STT provider.
     *
     * @param chunk The audio chunk to process
     * @return Result indicating success or failure
     */
    Result<Void> processAudioChunk(AudioChunk chunk);

    /**
     * Stops the STT session and returns the final transcript.
     *
     * @param streamSid The Twilio stream SID
     * @return Result containing the final transcript or error
     */
    Result<String> stopSession(String streamSid);

    /**
     * Registers a callback to be invoked when a transcript segment is received.
     *
     * @param streamSid The Twilio stream SID
     * @param callback  The callback to invoke with transcript segments
     */
    void onTranscriptSegment(String streamSid, Consumer<TranscriptSegment> callback);
}
