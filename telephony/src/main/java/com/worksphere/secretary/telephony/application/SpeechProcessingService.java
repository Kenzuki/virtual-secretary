package com.worksphere.secretary.telephony.application;

import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.domain.event.TranscriptFinalized;
import com.worksphere.secretary.telephony.domain.event.TranscriptSegmentReceived;
import com.worksphere.secretary.telephony.domain.model.AudioChunk;
import com.worksphere.secretary.telephony.domain.model.TranscriptSegment;
import com.worksphere.secretary.telephony.repository.MediaStreamSessionRepository;
import com.worksphere.secretary.telephony.domain.service.SpeechToTextService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Application service orchestrating speech processing for media streams.
 * Coordinates between STT service, repository, and event publishing.
 */
@Service
public class SpeechProcessingService {

    private static final Logger logger = LoggerFactory.getLogger(SpeechProcessingService.class);

    private final SpeechToTextService speechToTextService;
    private final MediaStreamSessionRepository sessionRepository;
    private final ApplicationEventPublisher eventPublisher;

    public SpeechProcessingService(
            SpeechToTextService speechToTextService,
            MediaStreamSessionRepository sessionRepository,
            ApplicationEventPublisher eventPublisher
    ) {
        this.speechToTextService = speechToTextService;
        this.sessionRepository = sessionRepository;
        this.eventPublisher = eventPublisher;
    }

    /**
     * Initializes STT processing for a new media stream session.
     *
     * @param streamSid The Twilio stream SID
     * @param callId    The associated call ID
     */
    @Transactional
    public void initializeForSession(String streamSid, UUID callId) {
        logger.info("Initializing STT for stream={}, callId={}", streamSid, callId);

        var result = speechToTextService.startSession(streamSid, callId);
        if (result.isFailure()) {
            logger.error("Failed to start STT session for stream={}: {}", streamSid, result.getError());
            return;
        }

        // Register callback for transcript segments
        speechToTextService.onTranscriptSegment(streamSid, segment ->
                handleTranscriptSegment(streamSid, segment)
        );

        logger.debug("STT session initialized successfully for stream={}", streamSid);
    }

    /**
     * Processes an audio chunk through the STT service.
     *
     * @param chunk The audio chunk to process
     * @return Result indicating success or failure
     */
    public Result<Void> processAudioChunk(AudioChunk chunk) {
        return speechToTextService.processAudioChunk(chunk);
    }

    /**
     * Handles a transcript segment received from STT service.
     * Publishes domain events and updates session state for final segments.
     *
     * @param streamSid The stream SID
     * @param segment   The transcript segment
     */
    @Transactional
    public void handleTranscriptSegment(String streamSid, TranscriptSegment segment) {
        var sessionOpt = sessionRepository.findByStreamSid(streamSid);
        if (sessionOpt.isEmpty()) {
            logger.warn("Received transcript for unknown stream: {}", streamSid);
            return;
        }

        var session = sessionOpt.get();

        // Publish segment received event
        var segmentEvent = new TranscriptSegmentReceived(
                streamSid,
                session.getCallId(),
                segment.text(),
                segment.confidence(),
                segment.isFinal()
        );
        eventPublisher.publishEvent(segmentEvent);

        // Update session with final segments only
        if (segment.isFinal()) {
            session.appendTranscriptSegment(segment);
            sessionRepository.save(session);
            logger.debug("Appended final segment to transcript for stream={}: '{}'",
                    streamSid, segment.text());
        } else {
            logger.trace("Received interim segment for stream={}: '{}'", streamSid, segment.text());
        }
    }

    /**
     * Finalizes STT processing when a media stream ends.
     *
     * @param streamSid The Twilio stream SID
     */
    @Transactional
    public void finalizeForSession(String streamSid) {
        logger.info("Finalizing STT for stream={}", streamSid);

        var transcriptResult = speechToTextService.stopSession(streamSid);
        if (transcriptResult.isFailure()) {
            logger.error("Failed to stop STT session for stream={}: {}",
                    streamSid, transcriptResult.getError());
            return;
        }

        var sessionOpt = sessionRepository.findByStreamSid(streamSid);
        if (sessionOpt.isEmpty()) {
            logger.warn("Cannot finalize transcript for unknown stream: {}", streamSid);
            return;
        }

        var session = sessionOpt.get();
        String finalTranscript = transcriptResult.getValue().orElse("");

        // Calculate average confidence (simplified - in real impl would track per segment)
        // For now, we'll use a placeholder value or extract from STT service
        double averageConfidence = 0.85; // TODO: Calculate from accumulated segments

        session.finalizeTranscript(averageConfidence);
        sessionRepository.save(session);

        // Use transcript from STT service or fall back to accumulated transcript
        String transcriptToPublish = !finalTranscript.isBlank()
                ? finalTranscript
                : (session.getCurrentTranscript() != null ? session.getCurrentTranscript() : "");

        // Publish finalized event
        var finalizedEvent = new TranscriptFinalized(
                streamSid,
                session.getCallId(),
                transcriptToPublish,
                averageConfidence
        );
        eventPublisher.publishEvent(finalizedEvent);

        logger.info("STT finalized for stream={}. Transcript length: {} chars, confidence: {}",
                streamSid,
                transcriptToPublish.length(),
                averageConfidence);
    }
}
