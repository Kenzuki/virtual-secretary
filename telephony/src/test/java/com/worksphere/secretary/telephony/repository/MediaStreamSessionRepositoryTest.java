package com.worksphere.secretary.telephony.repository;

import com.worksphere.secretary.telephony.domain.model.MediaStreamSession;
import com.worksphere.secretary.telephony.domain.model.StreamStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class MediaStreamSessionRepositoryTest {

    @Autowired
    private MediaStreamSessionRepository repository;

    @Test
    void shouldSaveAndFindById() {
        // Given
        MediaStreamSession session = createSession(UUID.randomUUID(), "MZ1234567890", "CA12345678901234567890123456789012");

        // When
        MediaStreamSession saved = repository.save(session);

        // Then
        assertThat(saved.getId()).isNotNull();
        assertThat(repository.findById(saved.getId())).isPresent();
    }

    @Test
    void shouldFindByStreamSid() {
        // Given
        String streamSid = "MZ1234567890abcdefghij";
        MediaStreamSession session = createSession(UUID.randomUUID(), streamSid, "CA12345678901234567890123456789012");
        repository.save(session);

        // When
        Optional<MediaStreamSession> found = repository.findByStreamSid(streamSid);

        // Then
        assertThat(found).isPresent();
        assertThat(found.get().getStreamSid()).isEqualTo(streamSid);
    }

    @Test
    void shouldReturnEmptyWhenStreamSidNotFound() {
        // When
        Optional<MediaStreamSession> found = repository.findByStreamSid("nonexistent-stream-sid");

        // Then
        assertThat(found).isEmpty();
    }

    @Test
    void shouldFindByCallId() {
        // Given
        UUID callId = UUID.randomUUID();
        MediaStreamSession session = createSession(callId, "MZabc123", "CA12345678901234567890123456789012");
        repository.save(session);

        // When
        Optional<MediaStreamSession> found = repository.findByCallId(callId);

        // Then
        assertThat(found).isPresent();
        assertThat(found.get().getCallId()).isEqualTo(callId);
    }

    @Test
    void shouldReturnEmptyWhenCallIdNotFound() {
        // When
        Optional<MediaStreamSession> found = repository.findByCallId(UUID.randomUUID());

        // Then
        assertThat(found).isEmpty();
    }

    @Test
    void shouldFindByStatus() {
        // Given
        UUID callId1 = UUID.randomUUID();
        UUID callId2 = UUID.randomUUID();
        UUID callId3 = UUID.randomUUID();

        MediaStreamSession connected = createSession(callId1, "MZconnected1", "CA10000000000000000000000000000001");
        MediaStreamSession active = createSession(callId2, "MZactive1234", "CA20000000000000000000000000000002");
        active.activate();
        MediaStreamSession stopped = createSession(callId3, "MZstopped123", "CA30000000000000000000000000000003");
        stopped.stop();

        repository.saveAll(List.of(connected, active, stopped));

        // When
        List<MediaStreamSession> connectedSessions = repository.findByStatus(StreamStatus.CONNECTED);
        List<MediaStreamSession> activeSessions = repository.findByStatus(StreamStatus.ACTIVE);
        List<MediaStreamSession> stoppedSessions = repository.findByStatus(StreamStatus.STOPPED);

        // Then
        assertThat(connectedSessions).hasSize(1);
        assertThat(connectedSessions.getFirst().getStreamSid()).isEqualTo("MZconnected1");
        assertThat(activeSessions).hasSize(1);
        assertThat(activeSessions.getFirst().getStreamSid()).isEqualTo("MZactive1234");
        assertThat(stoppedSessions).hasSize(1);
        assertThat(stoppedSessions.getFirst().getStreamSid()).isEqualTo("MZstopped123");
    }

    @Test
    void shouldFindMultipleSessionsWithSameStatus() {
        // Given
        for (int i = 0; i < 5; i++) {
            MediaStreamSession session = createSession(
                    UUID.randomUUID(),
                    String.format("MZstream%04d", i),
                    String.format("CA%032d", i)
            );
            session.activate();
            repository.save(session);
        }

        // When
        List<MediaStreamSession> activeSessions = repository.findByStatus(StreamStatus.ACTIVE);

        // Then
        assertThat(activeSessions).hasSize(5);
        assertThat(activeSessions).allMatch(s -> s.getStatus() == StreamStatus.ACTIVE);
    }

    @Test
    void shouldReturnEmptyListWhenNoSessionsWithStatus() {
        // When
        List<MediaStreamSession> errorSessions = repository.findByStatus(StreamStatus.ERROR);

        // Then
        assertThat(errorSessions).isEmpty();
    }

    @Test
    void shouldTrackStateTransitions() {
        // Given
        MediaStreamSession session = createSession(UUID.randomUUID(), "MZlifecycle1", "CA12345678901234567890123456789012");
        repository.save(session);

        assertThat(session.getStatus()).isEqualTo(StreamStatus.CONNECTED);

        // When - activate
        session.activate();
        repository.save(session);

        // Then
        Optional<MediaStreamSession> activated = repository.findByStreamSid("MZlifecycle1");
        assertThat(activated).isPresent();
        assertThat(activated.get().getStatus()).isEqualTo(StreamStatus.ACTIVE);

        // When - stop
        activated.get().stop();
        repository.save(activated.get());

        // Then
        Optional<MediaStreamSession> stopped = repository.findByStreamSid("MZlifecycle1");
        assertThat(stopped).isPresent();
        assertThat(stopped.get().getStatus()).isEqualTo(StreamStatus.STOPPED);
        assertThat(stopped.get().getEndedAt()).isNotNull();
    }

    private MediaStreamSession createSession(UUID callId, String streamSid, String twilioCallSid) {
        return MediaStreamSession.start(callId, streamSid, twilioCallSid);
    }
}
