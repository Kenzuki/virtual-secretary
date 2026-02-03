-- Stage 7.1: Twilio Integration
-- Calls table for managing phone call lifecycle

CREATE TABLE calls (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    twilio_call_sid VARCHAR(34) NOT NULL UNIQUE,
    caller_id VARCHAR(20) NOT NULL,
    recipient_number VARCHAR(20),
    direction VARCHAR(10) NOT NULL CHECK (direction IN ('INBOUND', 'OUTBOUND')),
    status VARCHAR(20) NOT NULL CHECK (status IN ('INITIATED', 'IN_PROGRESS', 'COMPLETED', 'FAILED', 'NO_ANSWER')),
    conversation_id UUID REFERENCES conversations(id) ON DELETE SET NULL,
    recording_url VARCHAR(500),
    recording_duration INTEGER CHECK (recording_duration >= 0),
    duration INTEGER CHECK (duration >= 0),
    started_at TIMESTAMP NOT NULL,
    answered_at TIMESTAMP,
    ended_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Indexes for performance
CREATE INDEX idx_calls_tenant_id ON calls(tenant_id);
CREATE INDEX idx_calls_twilio_call_sid ON calls(twilio_call_sid);
CREATE INDEX idx_calls_caller_id ON calls(caller_id);
CREATE INDEX idx_calls_status ON calls(status);
CREATE INDEX idx_calls_conversation_id ON calls(conversation_id);
CREATE INDEX idx_calls_created_at ON calls(created_at DESC);
CREATE INDEX idx_calls_direction ON calls(direction);

-- Composite indexes for common queries
CREATE INDEX idx_calls_tenant_status ON calls(tenant_id, status);
CREATE INDEX idx_calls_tenant_created ON calls(tenant_id, created_at DESC);

-- Comments for documentation
COMMENT ON TABLE calls IS 'Phone calls managed through Twilio integration';
COMMENT ON COLUMN calls.id IS 'Primary key (UUID)';
COMMENT ON COLUMN calls.tenant_id IS 'Reference to tenant owning this call';
COMMENT ON COLUMN calls.twilio_call_sid IS 'Twilio Call SID (unique identifier from Twilio, e.g., CA...)';
COMMENT ON COLUMN calls.caller_id IS 'Caller phone number in E.164 format (e.g., +48123456789)';
COMMENT ON COLUMN calls.recipient_number IS 'Recipient phone number (null for inbound calls)';
COMMENT ON COLUMN calls.direction IS 'Call direction: INBOUND or OUTBOUND';
COMMENT ON COLUMN calls.status IS 'Current call status: INITIATED, IN_PROGRESS, COMPLETED, FAILED, NO_ANSWER';
COMMENT ON COLUMN calls.conversation_id IS 'Link to conversation (if any)';
COMMENT ON COLUMN calls.recording_url IS 'URL to the call recording (if available)';
COMMENT ON COLUMN calls.recording_duration IS 'Duration of the recording in seconds';
COMMENT ON COLUMN calls.duration IS 'Total call duration in seconds';
COMMENT ON COLUMN calls.started_at IS 'Timestamp when the call was initiated';
COMMENT ON COLUMN calls.answered_at IS 'Timestamp when the call was answered';
COMMENT ON COLUMN calls.ended_at IS 'Timestamp when the call ended';
COMMENT ON COLUMN calls.created_at IS 'Timestamp when the record was created';
COMMENT ON COLUMN calls.updated_at IS 'Timestamp when the record was last updated';
