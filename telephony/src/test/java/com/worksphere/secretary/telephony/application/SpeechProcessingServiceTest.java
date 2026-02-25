package com.worksphere.secretary.telephony.application;

import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.domain.event.TranscriptFinalized;
import com.worksphere.secretary.telephony.domain.model.MediaStreamSession;
import com.worksphere.secretary.telephony.domain.model.TranscriptSegment;
import com.worksphere.secretary.telephony.domain.service.SpeechToTextService;
import com.worksphere.secretary.telephony.repository.MediaStreamSessionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SpeechProcessingServiceTest {

    @Mock
    private SpeechToTextService speechToTextService;

    @Mock
    private MediaStreamSessionRepository sessionRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private SpeechProcessingService service;

    private static final String STREAM_SID = "MZ-test-stream-sid";
    private static final UUID CALL_ID = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new SpeechProcessingService(speechToTextService, sessionRepository, eventPublisher);
    }

    @Test
    void finalizeForSession_shouldComputeAverageConfidenceFromFinalSegments() {
        // Given
        MediaStreamSession session = MediaStreamSession.start(CALL_ID, STREAM_SID, "CA-twilio-sid");
        when(sessionRepository.findByStreamSid(STREAM_SID)).thenReturn(Optional.of(session));
        when(speechToTextService.stopSession(STREAM_SID)).thenReturn(Result.success("full transcript"));

        service.handleTranscriptSegment(STREAM_SID, TranscriptSegment.finalSegment("hello", 0.8, 1));
        service.handleTranscriptSegment(STREAM_SID, TranscriptSegment.finalSegment("world", 0.9, 2));
        service.handleTranscriptSegment(STREAM_SID, TranscriptSegment.finalSegment("test", 0.7, 3));

        // When
        service.finalizeForSession(STREAM_SID);

        // Then
        ArgumentCaptor<TranscriptFinalized> eventCaptor = ArgumentCaptor.forClass(TranscriptFinalized.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());

        double expectedAvg = (0.8 + 0.9 + 0.7) / 3.0;
        assertThat(eventCaptor.getValue().getAverageConfidence())
                .isCloseTo(expectedAvg, within(0.0001));
    }

    @Test
    void finalizeForSession_shouldIgnoreInterimSegmentsForConfidence() {
        // Given
        MediaStreamSession session = MediaStreamSession.start(CALL_ID, STREAM_SID, "CA-twilio-sid");
        when(sessionRepository.findByStreamSid(STREAM_SID)).thenReturn(Optional.of(session));
        when(speechToTextService.stopSession(STREAM_SID)).thenReturn(Result.success("full transcript"));

        service.handleTranscriptSegment(STREAM_SID, TranscriptSegment.interimSegment("partial", 0.5, 1));
        service.handleTranscriptSegment(STREAM_SID, TranscriptSegment.finalSegment("final text", 0.9, 2));

        // When
        service.finalizeForSession(STREAM_SID);

        // Then
        ArgumentCaptor<TranscriptFinalized> eventCaptor = ArgumentCaptor.forClass(TranscriptFinalized.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());

        assertThat(eventCaptor.getValue().getAverageConfidence())
                .isCloseTo(0.9, within(0.0001));
    }

    @Test
    void finalizeForSession_shouldUseZeroConfidenceWhenNoSegmentsProcessed() {
        // Given
        MediaStreamSession session = MediaStreamSession.start(CALL_ID, STREAM_SID, "CA-twilio-sid");
        when(sessionRepository.findByStreamSid(STREAM_SID)).thenReturn(Optional.of(session));
        when(speechToTextService.stopSession(STREAM_SID)).thenReturn(Result.success(""));

        // When
        service.finalizeForSession(STREAM_SID);

        // Then
        ArgumentCaptor<TranscriptFinalized> eventCaptor = ArgumentCaptor.forClass(TranscriptFinalized.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());

        assertThat(eventCaptor.getValue().getAverageConfidence()).isEqualTo(0.0);
    }
}
