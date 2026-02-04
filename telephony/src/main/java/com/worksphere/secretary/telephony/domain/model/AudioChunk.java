package com.worksphere.secretary.telephony.domain.model;

import org.jspecify.annotations.NonNull;

import java.time.Instant;
import java.util.Base64;

/**
 * Represents a single chunk of audio data in a media stream.
 * This is a transient value object (not persisted to database).
 */
public record AudioChunk(
        String streamSid,
        long sequenceNumber,
        byte[] audioData,
        Instant timestamp
) {
    /**
     * Creates an AudioChunk from Base64-encoded audio data (Twilio format).
     *
     * @param streamSid      The Twilio stream SID
     * @param sequenceNumber Sequence number from Twilio
     * @param base64Audio    Base64-encoded mulaw audio data
     * @return AudioChunk with decoded audio data
     */
    public static AudioChunk fromBase64(String streamSid, long sequenceNumber, String base64Audio) {
        byte[] audioData = Base64.getDecoder().decode(base64Audio);
        return new AudioChunk(streamSid, sequenceNumber, audioData, Instant.now());
    }

    /**
     * Encodes the audio data to Base64 format for sending to Twilio.
     *
     * @return Base64-encoded audio data
     */
    public String toBase64() {
        return Base64.getEncoder().encodeToString(audioData);
    }

    /**
     * @return Size of the audio data in bytes
     */
    public int size() {
        return audioData != null ? audioData.length : 0;
    }

    @Override
    public @NonNull String toString() {
        return "AudioChunk{" +
                "streamSid='" + streamSid + '\'' +
                ", sequenceNumber=" + sequenceNumber +
                ", size=" + size() +
                ", timestamp=" + timestamp +
                '}';
    }
}
