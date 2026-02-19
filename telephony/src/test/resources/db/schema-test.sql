-- H2 compatibility: create jsonb as an alias for varchar
CREATE DOMAIN IF NOT EXISTS JSONB AS TEXT;

-- Test schema for telephony module (H2-compatible)
CREATE TABLE IF NOT EXISTS calls (
    id UUID NOT NULL PRIMARY KEY,
    tenant_id UUID NOT NULL,
    twilio_call_sid VARCHAR(34) NOT NULL UNIQUE,
    caller_id VARCHAR(20),
    recipient_number VARCHAR(20),
    direction VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    recording_url VARCHAR(500),
    recording_duration INTEGER,
    conversation_id UUID,
    duration_seconds INTEGER,
    failure_reason VARCHAR(500),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    answered_at TIMESTAMP,
    ended_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS escalation_sessions (
    id UUID NOT NULL PRIMARY KEY,
    call_id UUID,
    tenant_id UUID,
    reason VARCHAR(500),
    status VARCHAR(20),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS tenant_phone_numbers (
    id           UUID        NOT NULL PRIMARY KEY,
    tenant_id    UUID        NOT NULL,
    phone_number VARCHAR(20) NOT NULL UNIQUE,
    is_active    BOOLEAN     NOT NULL DEFAULT TRUE,
    label        VARCHAR(100),
    created_at   TIMESTAMP   NOT NULL,
    updated_at   TIMESTAMP   NOT NULL
);

CREATE TABLE IF NOT EXISTS media_stream_sessions (
    id UUID NOT NULL PRIMARY KEY,
    call_id UUID NOT NULL,
    stream_sid VARCHAR(34) NOT NULL UNIQUE,
    twilio_call_sid VARCHAR(34) NOT NULL,
    status VARCHAR(20) NOT NULL,
    codec VARCHAR(20),
    sample_rate INTEGER,
    track VARCHAR(20),
    custom_parameters TEXT,
    started_at TIMESTAMP NOT NULL,
    ended_at TIMESTAMP,
    total_audio_chunks_received BIGINT NOT NULL DEFAULT 0,
    total_audio_chunks_sent BIGINT NOT NULL DEFAULT 0,
    current_transcript TEXT,
    transcript_confidence DOUBLE,
    transcript_finalized_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);
