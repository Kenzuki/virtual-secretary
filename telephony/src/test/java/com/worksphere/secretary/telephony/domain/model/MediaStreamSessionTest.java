package com.worksphere.secretary.telephony.domain.model;

import com.worksphere.secretary.domain.core.Result;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class MediaStreamSessionTest {

    @Test
    void shouldCreateNewSessionInConnectedState() {
        // Given
        UUID callId = UUID.randomUUID();
        String streamSid = "MZ1234567890";
        String twilioCallSid = "CA1234567890";

        // When
        MediaStreamSession session = MediaStreamSession.start(callId, streamSid, twilioCallSid);

        // Then
        assertNotNull(session.getId());
        assertEquals(callId, session.getCallId());
        assertEquals(streamSid, session.getStreamSid());
        assertEquals(twilioCallSid, session.getTwilioCallSid());
        assertEquals(StreamStatus.CONNECTED, session.getStatus());
        assertNotNull(session.getStartedAt());
        assertNull(session.getEndedAt());
        assertEquals(0, session.getTotalAudioChunksReceived());
        assertEquals(0, session.getTotalAudioChunksSent());
    }

    @Test
    void shouldTransitionToActiveState() {
        // Given
        MediaStreamSession session = createTestSession();
        assertEquals(StreamStatus.CONNECTED, session.getStatus());

        // When
        Result<MediaStreamSession> result = session.activate();

        // Then
        assertTrue(result.isSuccess());
        assertEquals(StreamStatus.ACTIVE, session.getStatus());
    }

    @Test
    void shouldNotActivateFromNonConnectedState() {
        // Given
        MediaStreamSession session = createTestSession();
        session.activate();
        session.stop();

        // When
        Result<MediaStreamSession> result = session.activate();

        // Then
        assertTrue(result.isFailure());
        assertTrue(result.getError().isPresent());
        assertTrue(result.getError().get().contains("Cannot activate"));
    }

    @Test
    void shouldTransitionToStoppedState() {
        // Given
        MediaStreamSession session = createTestSession();
        session.activate();

        // When
        Result<MediaStreamSession> result = session.stop();

        // Then
        assertTrue(result.isSuccess());
        assertEquals(StreamStatus.STOPPED, session.getStatus());
        assertNotNull(session.getEndedAt());
    }

    @Test
    void shouldNotStopFromTerminalState() {
        // Given
        MediaStreamSession session = createTestSession();
        session.stop();

        // When
        Result<MediaStreamSession> result = session.stop();

        // Then
        assertTrue(result.isFailure());
        assertTrue(result.getError().isPresent());
        assertTrue(result.getError().get().contains("terminal state"));
    }

    @Test
    void shouldRecordReceivedChunks() {
        // Given
        MediaStreamSession session = createTestSession();
        assertEquals(0, session.getTotalAudioChunksReceived());

        // When
        session.recordReceivedChunk();
        session.recordReceivedChunk();

        // Then
        assertEquals(2, session.getTotalAudioChunksReceived());
    }

    @Test
    void shouldRecordSentChunks() {
        // Given
        MediaStreamSession session = createTestSession();
        assertEquals(0, session.getTotalAudioChunksSent());

        // When
        session.recordSentChunk();

        // Then
        assertEquals(1, session.getTotalAudioChunksSent());
    }

    @Test
    void shouldMarkAsError() {
        // Given
        MediaStreamSession session = createTestSession();
        session.activate();

        // When
        Result<MediaStreamSession> result = session.markAsError();

        // Then
        assertTrue(result.isSuccess());
        assertEquals(StreamStatus.ERROR, session.getStatus());
        assertNotNull(session.getEndedAt());
    }

    private MediaStreamSession createTestSession() {
        return MediaStreamSession.start(
                UUID.randomUUID(),
                "MZ1234567890",
                "CA1234567890"
        );
    }
}
