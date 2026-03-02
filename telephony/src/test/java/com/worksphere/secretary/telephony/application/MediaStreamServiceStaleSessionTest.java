package com.worksphere.secretary.telephony.application;

import com.worksphere.secretary.telephony.domain.model.MediaStreamSession;
import com.worksphere.secretary.telephony.domain.model.StreamStatus;
import com.worksphere.secretary.telephony.repository.CallRepository;
import com.worksphere.secretary.telephony.repository.MediaStreamSessionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("MediaStreamService — cleanupStaleSessions()")
class MediaStreamServiceStaleSessionTest {

    @Mock private MediaStreamSessionRepository sessionRepository;
    @Mock private AudioBufferManager audioBufferManager;
    @Mock private SpeechProcessingService speechProcessingService;
    @Mock private SpeechSynthesisService speechSynthesisService;
    @Mock private CallRepository callRepository;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private TwilioMarkTracker twilioMarkTracker;
    @Mock private TransactionTemplate transactionTemplate;

    private MediaStreamService service;

    @BeforeEach
    void setUp() {
        service = new MediaStreamService(
                sessionRepository,
                audioBufferManager,
                speechProcessingService,
                speechSynthesisService,
                callRepository,
                eventPublisher,
                twilioMarkTracker,
                VoicePipelineProperties.withDefaults(),
                transactionTemplate
        );

        // Default: execute callbacks directly without a real transaction
        lenient().doAnswer(invocation -> {
            TransactionCallback<?> callback = invocation.getArgument(0);
            return callback.doInTransaction(mock(TransactionStatus.class));
        }).when(transactionTemplate).execute(any());
    }

    @Test
    @DisplayName("stale sessions are detected and resources are cleaned up")
    void staleSessionsAreCleanedUp() {
        // Given: one stale ACTIVE session
        String streamSid = "stale-stream-1";
        MediaStreamSession staleSession = mock(MediaStreamSession.class);
        when(staleSession.getStreamSid()).thenReturn(streamSid);
        when(staleSession.getStartedAt()).thenReturn(LocalDateTime.now().minusMinutes(10));

        when(sessionRepository.findByStatus(StreamStatus.ACTIVE)).thenReturn(List.of(staleSession));

        // When
        service.cleanupStaleSessions();

        // Then: per-stream resources are released
        verify(audioBufferManager).clearBuffers(streamSid);
        verify(twilioMarkTracker).cleanupForStream(streamSid);
    }

    @Test
    @DisplayName("failure on one session does not prevent cleanup of subsequent sessions")
    void failureOnOneSessionDoesNotPreventOthers() {
        // Given: two stale sessions
        String sid1 = "stale-stream-1";
        String sid2 = "stale-stream-2";

        MediaStreamSession session1 = mock(MediaStreamSession.class);
        when(session1.getStreamSid()).thenReturn(sid1);
        when(session1.getStartedAt()).thenReturn(LocalDateTime.now().minusMinutes(10));

        MediaStreamSession session2 = mock(MediaStreamSession.class);
        when(session2.getStreamSid()).thenReturn(sid2);
        when(session2.getStartedAt()).thenReturn(LocalDateTime.now().minusMinutes(10));

        when(sessionRepository.findByStatus(StreamStatus.ACTIVE)).thenReturn(List.of(session1, session2));

        // Override: first call is the query (invoke normally), second write throws, third write succeeds
        AtomicInteger callCount = new AtomicInteger(0);
        doAnswer(invocation -> {
            int call = callCount.getAndIncrement();
            if (call == 0) {
                TransactionCallback<?> callback = invocation.getArgument(0);
                return callback.doInTransaction(mock(TransactionStatus.class));
            } else if (call == 1) {
                throw new RuntimeException("Simulated DB error on session 1");
            } else {
                TransactionCallback<?> callback = invocation.getArgument(0);
                return callback.doInTransaction(mock(TransactionStatus.class));
            }
        }).when(transactionTemplate).execute(any());

        // When
        service.cleanupStaleSessions();

        // Then: session 1 resources are NOT cleaned (exception before cleanupSessionResources)
        verify(audioBufferManager, never()).clearBuffers(sid1);
        verify(twilioMarkTracker, never()).cleanupForStream(sid1);

        // And: session 2 is still cleaned up despite session 1 failure
        verify(audioBufferManager).clearBuffers(sid2);
        verify(twilioMarkTracker).cleanupForStream(sid2);
    }

    @Test
    @DisplayName("no-op when no stale sessions found")
    void noOpWhenNoStaleSessions() {
        // Given: no stale sessions in the repository
        when(sessionRepository.findByStatus(StreamStatus.ACTIVE)).thenReturn(List.of());

        // When
        service.cleanupStaleSessions();

        // Then: no cleanup or DB writes performed
        verifyNoInteractions(audioBufferManager);
        verifyNoInteractions(twilioMarkTracker);
        verify(sessionRepository, never()).save(any());
    }
}
