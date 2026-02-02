-- Migration V8: Outbox Messages Table (Outbox Pattern)
-- Description: Creates outbox_messages table for reliable webhook delivery using the Transactional Outbox Pattern

-- Create outbox_messages table for reliable webhook delivery (Outbox Pattern)
CREATE TABLE outbox_messages (
    message_id UUID PRIMARY KEY,
    tenant_id VARCHAR(255) NOT NULL,
    event_type VARCHAR(255) NOT NULL,
    aggregate_type VARCHAR(255) NOT NULL,
    aggregate_id VARCHAR(255) NOT NULL,
    payload TEXT NOT NULL,
    status VARCHAR(50) NOT NULL,
    retry_count INTEGER NOT NULL DEFAULT 0,
    max_retries INTEGER NOT NULL DEFAULT 5,
    created_at TIMESTAMP NOT NULL,
    scheduled_at TIMESTAMP NOT NULL,
    processed_at TIMESTAMP,
    last_error VARCHAR(1000)
);

-- Create indexes for outbox_messages
CREATE INDEX idx_outbox_status ON outbox_messages(status);
CREATE INDEX idx_outbox_tenant ON outbox_messages(tenant_id);
CREATE INDEX idx_outbox_scheduled ON outbox_messages(scheduled_at);
CREATE INDEX idx_outbox_status_scheduled ON outbox_messages(status, scheduled_at);

-- Table comments
COMMENT ON TABLE outbox_messages IS 'Outbox pattern for reliable webhook delivery (guarantees at-least-once delivery)';
COMMENT ON COLUMN outbox_messages.status IS 'Message status: PENDING, SENT, FAILED, DEAD_LETTER';
COMMENT ON COLUMN outbox_messages.retry_count IS 'Number of delivery attempts';
COMMENT ON COLUMN outbox_messages.max_retries IS 'Maximum number of retry attempts before moving to dead letter';
COMMENT ON COLUMN outbox_messages.scheduled_at IS 'Timestamp when the message should be sent (supports delayed delivery)';
COMMENT ON COLUMN outbox_messages.processed_at IS 'Timestamp when the message was successfully delivered';
COMMENT ON COLUMN outbox_messages.last_error IS 'Last error message from failed delivery attempt';