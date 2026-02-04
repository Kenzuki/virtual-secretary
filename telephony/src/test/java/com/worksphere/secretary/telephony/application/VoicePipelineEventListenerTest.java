package com.worksphere.secretary.telephony.application;

import com.worksphere.secretary.conversation.application.dto.ConversationResponse;
import com.worksphere.secretary.conversation.domain.model.ConversationAction;
import com.worksphere.secretary.conversation.domain.model.ConversationState;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.domain.event.TranscriptFinalized;
import com.worksphere.secretary.telephony.domain.event.TranscriptSegmentReceived;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VoicePipelineEventListenerTest {

    @Mock
    private VoiceProcessingOrchestrator orchestrator;

    private VoicePipelineEventListener listener;

    private static final String STREAM_SID = "test-stream-sid";
    private static final UUID CALL_ID = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        listener = new VoicePipelineEventListener(orchestrator);
    }

    @Test
    void onTranscriptSegmentReceived_shouldProcessFinalSegment() {
        // Given
        String transcript = "Chciałbym umówić wizytę";
        double confidence = 0.85;
        TranscriptSegmentReceived event = new TranscriptSegmentReceived(
                STREAM_SID,
                CALL_ID,
                transcript,
                confidence,
                true // final
        );

        ConversationResponse mockResponse = ConversationResponse.of(
                UUID.randomUUID(),
                "Oczywiście, na kiedy?",
                ConversationAction.CONTINUE_SLOT_FILLING,
                ConversationState.SLOT_FILLING,
                false,
                Collections.emptyMap(),
                0.5
        );

        when(orchestrator.processTranscript(STREAM_SID, transcript, confidence))
                .thenReturn(Result.success(mockResponse));

        // When
        listener.onTranscriptSegmentReceived(event);

        // Wait a bit for async processing (in real test, use @Async test support)
        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        // Then
        verify(orchestrator).processTranscript(STREAM_SID, transcript, confidence);

        // Verify tracking
        String lastProcessed = listener.getLastProcessedTranscript(STREAM_SID);
        assertThat(lastProcessed).isEqualTo(transcript);
    }

    @Test
    void onTranscriptSegmentReceived_shouldSkipInterimSegment() {
        // Given
        String transcript = "Chciałb...";
        TranscriptSegmentReceived event = new TranscriptSegmentReceived(
                STREAM_SID,
                CALL_ID,
                transcript,
                0.7,
                false // interim
        );

        // When
        listener.onTranscriptSegmentReceived(event);

        // Then
        verifyNoInteractions(orchestrator);

        // Verify not tracked
        String lastProcessed = listener.getLastProcessedTranscript(STREAM_SID);
        assertThat(lastProcessed).isNull();
    }

    @Test
    void onTranscriptSegmentReceived_shouldSkipDuplicateSegment() {
        // Given
        String transcript = "Test duplicate";
        double confidence = 0.85;

        TranscriptSegmentReceived event1 = new TranscriptSegmentReceived(
                STREAM_SID,
                CALL_ID,
                transcript,
                confidence,
                true
        );

        TranscriptSegmentReceived event2 = new TranscriptSegmentReceived(
                STREAM_SID,
                CALL_ID,
                transcript, // Same transcript
                confidence,
                true
        );

        ConversationResponse mockResponse = ConversationResponse.of(
                UUID.randomUUID(),
                "Response",
                ConversationAction.WAIT,
                ConversationState.INFO_QUERY,
                false,
                Collections.emptyMap(),
                0.0
        );

        when(orchestrator.processTranscript(STREAM_SID, transcript, confidence))
                .thenReturn(Result.success(mockResponse));

        // When
        listener.onTranscriptSegmentReceived(event1);
        listener.onTranscriptSegmentReceived(event2); // Duplicate

        // Wait for async processing
        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        // Then
        verify(orchestrator, times(1)).processTranscript(STREAM_SID, transcript, confidence);
    }

    @Test
    void onTranscriptSegmentReceived_shouldHandleProcessingError() {
        // Given
        String transcript = "Test error";
        double confidence = 0.85;
        TranscriptSegmentReceived event = new TranscriptSegmentReceived(
                STREAM_SID,
                CALL_ID,
                transcript,
                confidence,
                true
        );

        when(orchestrator.processTranscript(STREAM_SID, transcript, confidence))
                .thenReturn(Result.failure("Processing error"));

        // When
        listener.onTranscriptSegmentReceived(event);

        // Wait for async processing
        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        // Then - Should not throw exception
        verify(orchestrator).processTranscript(STREAM_SID, transcript, confidence);
    }

    @Test
    void onTranscriptFinalized_shouldCleanupTracking() {
        // Given
        // First, process a segment to create tracking entry
        String transcript = "Test transcript";
        TranscriptSegmentReceived segmentEvent = new TranscriptSegmentReceived(
                STREAM_SID,
                CALL_ID,
                transcript,
                0.85,
                true
        );

        ConversationResponse mockResponse = ConversationResponse.of(
                UUID.randomUUID(),
                "Response",
                ConversationAction.WAIT,
                ConversationState.INFO_QUERY,
                false,
                Collections.emptyMap(),
                0.0
        );

        when(orchestrator.processTranscript(anyString(), anyString(), anyDouble()))
                .thenReturn(Result.success(mockResponse));

        listener.onTranscriptSegmentReceived(segmentEvent);

        // Verify tracking exists
        String lastProcessed = listener.getLastProcessedTranscript(STREAM_SID);
        assertThat(lastProcessed).isEqualTo(transcript);

        // When - Finalize event
        TranscriptFinalized finalizedEvent = new TranscriptFinalized(
                STREAM_SID,
                CALL_ID,
                "Full transcript: " + transcript,
                0.85
        );

        listener.onTranscriptFinalized(finalizedEvent);

        // Then - Tracking should be cleaned up
        String afterFinalize = listener.getLastProcessedTranscript(STREAM_SID);
        assertThat(afterFinalize).isNull();
    }

    @Test
    void clearTracking_shouldRemoveStreamTracking() {
        // Given
        String transcript = "Test transcript";
        TranscriptSegmentReceived event = new TranscriptSegmentReceived(
                STREAM_SID,
                CALL_ID,
                transcript,
                0.85,
                true
        );

        ConversationResponse mockResponse = ConversationResponse.of(
                UUID.randomUUID(),
                "Response",
                ConversationAction.WAIT,
                ConversationState.INFO_QUERY,
                false,
                Collections.emptyMap(),
                0.0
        );

        when(orchestrator.processTranscript(anyString(), anyString(), anyDouble()))
                .thenReturn(Result.success(mockResponse));

        listener.onTranscriptSegmentReceived(event);

        // Verify tracking exists
        assertThat(listener.getLastProcessedTranscript(STREAM_SID)).isNotNull();

        // When
        listener.clearTracking(STREAM_SID);

        // Then
        assertThat(listener.getLastProcessedTranscript(STREAM_SID)).isNull();
    }
}
