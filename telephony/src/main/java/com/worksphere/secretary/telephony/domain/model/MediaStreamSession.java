package com.worksphere.secretary.telephony.domain.model;

import com.worksphere.secretary.domain.core.Result;
import jakarta.persistence.*;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Aggregate root representing a media streaming session with Twilio.
 * Tracks the lifecycle and metrics of a WebSocket audio stream.
 */
@Entity
@Table(name = "media_stream_sessions")
public class MediaStreamSession {

    @Id
    private UUID id;

    @Column(name = "call_id", nullable = false)
    private UUID callId;

    @Column(name = "stream_sid", nullable = false, unique = true, length = 34)
    private String streamSid;

    @Column(name = "twilio_call_sid", nullable = false, length = 34)
    private String twilioCallSid;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private StreamStatus status;

    @Embedded
    private StreamMetadata metadata;

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "ended_at")
    private LocalDateTime endedAt;

    @Column(name = "total_audio_chunks_received", nullable = false)
    private long totalAudioChunksReceived = 0;

    @Column(name = "total_audio_chunks_sent", nullable = false)
    private long totalAudioChunksSent = 0;

    @Column(name = "current_transcript", columnDefinition = "TEXT")
    private String currentTranscript;

    @Column(name = "transcript_confidence")
    private Double transcriptConfidence;

    @Column(name = "transcript_finalized_at")
    private Instant transcriptFinalizedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected MediaStreamSession() {
        // JPA constructor
    }

    private MediaStreamSession(UUID id, UUID callId, String streamSid, String twilioCallSid) {
        this.id = id;
        this.callId = callId;
        this.streamSid = streamSid;
        this.twilioCallSid = twilioCallSid;
        this.status = StreamStatus.CONNECTED;
        this.startedAt = LocalDateTime.now();
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Factory method to start a new media stream session.
     *
     * @param callId        The associated call ID
     * @param streamSid     Twilio stream SID
     * @param twilioCallSid Twilio call SID
     * @return New MediaStreamSession in CONNECTED state
     */
    public static MediaStreamSession start(UUID callId, String streamSid, String twilioCallSid) {
        return new MediaStreamSession(UUID.randomUUID(), callId, streamSid, twilioCallSid);
    }

    /**
     * Transitions the session to ACTIVE state when streaming begins.
     *
     * @return Result containing the updated session or error
     */
    public Result<MediaStreamSession> activate() {
        if (this.status != StreamStatus.CONNECTED) {
            return Result.failure("Cannot activate stream in " + this.status + " state");
        }
        this.status = StreamStatus.ACTIVE;
        this.updatedAt = LocalDateTime.now();
        return Result.success(this);
    }

    /**
     * Sets the stream metadata from Twilio's start event.
     *
     * @param metadata Stream metadata
     */
    public void setMetadata(StreamMetadata metadata) {
        this.metadata = metadata;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Transitions the session to STOPPED state.
     *
     * @return Result containing the updated session or error
     */
    public Result<MediaStreamSession> stop() {
        if (this.status.isTerminal()) {
            return Result.failure("Stream already in terminal state: " + this.status);
        }
        this.status = StreamStatus.STOPPED;
        this.endedAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        return Result.success(this);
    }

    /**
     * Transitions the session to ERROR state.
     *
     * @return Result containing the updated session
     */
    public Result<MediaStreamSession> markAsError() {
        this.status = StreamStatus.ERROR;
        this.endedAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        return Result.success(this);
    }

    /**
     * Records that an audio chunk was received from Twilio.
     */
    public void recordReceivedChunk() {
        this.totalAudioChunksReceived++;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Records that an audio chunk was sent to Twilio.
     */
    public void recordSentChunk() {
        this.totalAudioChunksSent++;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Appends a transcript segment to the current transcript.
     * Only final segments are accumulated.
     *
     * @param segment The transcript segment to append
     */
    public void appendTranscriptSegment(TranscriptSegment segment) {
        if (segment.isFinal()) {
            if (this.currentTranscript == null) {
                this.currentTranscript = "";
            }
            this.currentTranscript += segment.text() + " ";
            this.updatedAt = LocalDateTime.now();
        }
    }

    /**
     * Finalizes the transcript by setting the finalization timestamp and average confidence.
     *
     * @param averageConfidence The average confidence score across all segments
     */
    public void finalizeTranscript(double averageConfidence) {
        this.transcriptFinalizedAt = Instant.now();
        this.transcriptConfidence = averageConfidence;
        this.updatedAt = LocalDateTime.now();
    }

    // Getters

    public UUID getId() {
        return id;
    }

    public UUID getCallId() {
        return callId;
    }

    public String getStreamSid() {
        return streamSid;
    }

    public String getTwilioCallSid() {
        return twilioCallSid;
    }

    public StreamStatus getStatus() {
        return status;
    }

    public StreamMetadata getMetadata() {
        return metadata;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public LocalDateTime getEndedAt() {
        return endedAt;
    }

    public long getTotalAudioChunksReceived() {
        return totalAudioChunksReceived;
    }

    public long getTotalAudioChunksSent() {
        return totalAudioChunksSent;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public String getCurrentTranscript() {
        return currentTranscript;
    }

    public Double getTranscriptConfidence() {
        return transcriptConfidence;
    }

    public Instant getTranscriptFinalizedAt() {
        return transcriptFinalizedAt;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    @Override
    public String toString() {
        return "MediaStreamSession{" +
                "id=" + id +
                ", callId=" + callId +
                ", streamSid='" + streamSid + '\'' +
                ", status=" + status +
                ", chunksReceived=" + totalAudioChunksReceived +
                ", chunksSent=" + totalAudioChunksSent +
                '}';
    }
}
