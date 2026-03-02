package com.worksphere.secretary.telephony.application;

import com.worksphere.secretary.telephony.domain.model.AudioChunk;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class AudioBufferManagerTest {

    private AudioBufferManager bufferManager;
    private static final String TEST_STREAM_SID = "test-stream-sid";

    @BeforeEach
    void setUp() {
        bufferManager = new AudioBufferManager(VoicePipelineProperties.withDefaults());
        bufferManager.createBuffers(TEST_STREAM_SID);
    }

    @Test
    void shouldBufferIncomingAudioChunk() {
        // Given
        AudioChunk chunk = AudioChunk.fromBase64(TEST_STREAM_SID, 1, "dGVzdA==");

        // When
        boolean buffered = bufferManager.bufferIncoming(chunk);

        // Then
        assertTrue(buffered);
        Optional<AudioChunk> retrieved = bufferManager.pollIncoming(TEST_STREAM_SID, 100);
        assertTrue(retrieved.isPresent());
        assertEquals(chunk.sequenceNumber(), retrieved.get().sequenceNumber());
    }

    @Test
    void shouldBufferOutgoingAudioChunk() {
        // Given
        byte[] audioData = new byte[]{1, 2, 3, 4};
        AudioChunk chunk = new AudioChunk(TEST_STREAM_SID, 1, audioData, java.time.Instant.now());

        // When
        boolean buffered = bufferManager.bufferOutgoing(chunk);

        // Then
        assertTrue(buffered);
        Optional<AudioChunk> retrieved = bufferManager.pollOutgoing(TEST_STREAM_SID);
        assertTrue(retrieved.isPresent());
        assertEquals(chunk.sequenceNumber(), retrieved.get().sequenceNumber());
    }

    @Test
    void shouldReturnEmptyWhenBufferEmpty() {
        // When
        Optional<AudioChunk> retrieved = bufferManager.pollOutgoing(TEST_STREAM_SID);

        // Then
        assertTrue(retrieved.isEmpty());
    }

    @Test
    void shouldClearBuffers() {
        // Given
        AudioChunk chunk = AudioChunk.fromBase64(TEST_STREAM_SID, 1, "dGVzdA==");
        bufferManager.bufferIncoming(chunk);

        // When
        bufferManager.clearBuffers(TEST_STREAM_SID);

        // Then
        Optional<AudioChunk> retrieved = bufferManager.pollIncoming(TEST_STREAM_SID, 100);
        assertTrue(retrieved.isEmpty());
    }

    @Test
    void shouldReturnBufferStats() {
        // Given
        AudioChunk chunk1 = AudioChunk.fromBase64(TEST_STREAM_SID, 1, "dGVzdA==");
        AudioChunk chunk2 = AudioChunk.fromBase64(TEST_STREAM_SID, 2, "dGVzdDI=");
        bufferManager.bufferIncoming(chunk1);
        bufferManager.bufferOutgoing(chunk2);

        // When
        AudioBufferManager.BufferStats stats = bufferManager.getStats(TEST_STREAM_SID);

        // Then
        assertEquals(1, stats.incomingSize());
        assertEquals(1, stats.outgoingSize());
    }

    @Test
    void shouldReturnTrueWhenSpeakingFlagSet() {
        // When
        bufferManager.markSpeakingStart(TEST_STREAM_SID);

        // Then: flag alone (buffer empty) is sufficient
        assertTrue(bufferManager.hasSpeakingAudio(TEST_STREAM_SID));
    }

    @Test
    void shouldReturnFalseAfterSpeakingFlagCleared() {
        // Given
        bufferManager.markSpeakingStart(TEST_STREAM_SID);

        // When
        bufferManager.markSpeakingEnd(TEST_STREAM_SID);

        // Then: flag cleared and buffer empty → false
        assertFalse(bufferManager.hasSpeakingAudio(TEST_STREAM_SID));
    }

    @Test
    void shouldReturnTrueWhenBufferNonEmptyRegardlessOfFlag() {
        // Given: no markSpeakingStart called
        byte[] audioData = new byte[]{1, 2, 3};
        AudioChunk chunk = new AudioChunk(TEST_STREAM_SID, 1, audioData, java.time.Instant.now());
        bufferManager.bufferOutgoing(chunk);

        // Then: buffer non-empty → true even without flag
        assertTrue(bufferManager.hasSpeakingAudio(TEST_STREAM_SID));
    }

    @Test
    void shouldClearSpeakingFlagOnClearBuffers() {
        // Given
        bufferManager.markSpeakingStart(TEST_STREAM_SID);

        // When
        bufferManager.clearBuffers(TEST_STREAM_SID);

        // Then: after clearBuffers the flag entry is removed → hasSpeakingAudio returns false
        assertFalse(bufferManager.hasSpeakingAudio(TEST_STREAM_SID));
    }
}
