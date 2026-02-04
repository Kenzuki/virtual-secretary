-- Create media stream sessions table
CREATE TABLE media_stream_sessions (
    id UUID PRIMARY KEY,
    call_id UUID NOT NULL REFERENCES calls(id),
    stream_sid VARCHAR(34) NOT NULL UNIQUE,
    twilio_call_sid VARCHAR(34) NOT NULL,
    status VARCHAR(20) NOT NULL,

    -- Metadata (embedded)
    codec VARCHAR(20),
    sample_rate INTEGER,
    track VARCHAR(20),
    custom_parameters JSONB,

    -- Timestamps
    started_at TIMESTAMP NOT NULL,
    ended_at TIMESTAMP,

    -- Metrics
    total_audio_chunks_received BIGINT DEFAULT 0,
    total_audio_chunks_sent BIGINT DEFAULT 0,

    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);

-- Indexes
CREATE INDEX idx_media_stream_sessions_call_id ON media_stream_sessions(call_id);
CREATE INDEX idx_media_stream_sessions_status ON media_stream_sessions(status);
CREATE INDEX idx_media_stream_sessions_twilio_call_sid ON media_stream_sessions(twilio_call_sid);

-- Comments
COMMENT ON TABLE media_stream_sessions IS 'Tracks WebSocket media streaming sessions with Twilio';
COMMENT ON COLUMN media_stream_sessions.stream_sid IS 'Twilio Media Stream SID';
COMMENT ON COLUMN media_stream_sessions.status IS 'Lifecycle status: CONNECTED, ACTIVE, STOPPED, ERROR';
COMMENT ON COLUMN media_stream_sessions.track IS 'Audio track configuration: inbound, outbound, or both_tracks';
