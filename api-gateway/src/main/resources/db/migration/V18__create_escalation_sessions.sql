-- Create escalation_sessions table for tracking call escalations
CREATE TABLE escalation_sessions (
    id UUID PRIMARY KEY,
    call_id UUID NOT NULL,
    tenant_id UUID NOT NULL,
    strategy VARCHAR(50) NOT NULL,
    status VARCHAR(30) NOT NULL,
    target_number VARCHAR(20),
    recording_url VARCHAR(500),
    created_at TIMESTAMP NOT NULL,
    completed_at TIMESTAMP,
    failure_reason TEXT,

    CONSTRAINT fk_escalation_call FOREIGN KEY (call_id) REFERENCES calls(id) ON DELETE CASCADE
);

-- Indexes for common queries
CREATE INDEX idx_escalation_call_id ON escalation_sessions(call_id);
CREATE INDEX idx_escalation_tenant_id ON escalation_sessions(tenant_id);
CREATE INDEX idx_escalation_created_at ON escalation_sessions(created_at);
CREATE INDEX idx_escalation_status ON escalation_sessions(status);
