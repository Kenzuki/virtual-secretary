-- Add transcript fields to media_stream_sessions
ALTER TABLE media_stream_sessions
    ADD COLUMN current_transcript TEXT,
    ADD COLUMN transcript_confidence DOUBLE PRECISION,
    ADD COLUMN transcript_finalized_at TIMESTAMP;

-- Index for searching transcripts (PostgreSQL full-text search with simple configuration)
CREATE INDEX idx_media_stream_sessions_transcript
    ON media_stream_sessions
    USING gin(to_tsvector('simple', current_transcript))
    WHERE current_transcript IS NOT NULL;

-- Comments
COMMENT ON COLUMN media_stream_sessions.current_transcript
    IS 'Accumulated transcript text from STT (final segments only)';
COMMENT ON COLUMN media_stream_sessions.transcript_confidence
    IS 'Average confidence score from STT (0.0-1.0)';
COMMENT ON COLUMN media_stream_sessions.transcript_finalized_at
    IS 'Timestamp when transcript was finalized at stream end';
