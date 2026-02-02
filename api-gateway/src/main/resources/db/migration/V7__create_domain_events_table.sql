-- Migration V7: Domain Events Table (Event Sourcing)
-- Description: Creates domain_events table for event sourcing and audit trail

-- Create domain_events table for event sourcing and audit trail
CREATE TABLE domain_events (
    event_id UUID PRIMARY KEY,
    tenant_id VARCHAR(255) NOT NULL,
    aggregate_type VARCHAR(255) NOT NULL,
    aggregate_id VARCHAR(255) NOT NULL,
    event_type VARCHAR(255) NOT NULL,
    event_data TEXT NOT NULL,
    occurred_on TIMESTAMP NOT NULL,
    stored_on TIMESTAMP NOT NULL
);

-- Create indexes for domain_events
CREATE INDEX idx_domain_events_tenant ON domain_events(tenant_id);
CREATE INDEX idx_domain_events_aggregate ON domain_events(aggregate_type, aggregate_id);
CREATE INDEX idx_domain_events_occurred_on ON domain_events(occurred_on);
CREATE INDEX idx_domain_events_event_type ON domain_events(event_type);

-- Table comments
COMMENT ON TABLE domain_events IS 'Event store for domain events (event sourcing pattern)';
COMMENT ON COLUMN domain_events.aggregate_type IS 'Type of aggregate that produced the event (e.g., Appointment, Conversation)';
COMMENT ON COLUMN domain_events.aggregate_id IS 'Identifier of the aggregate instance';
COMMENT ON COLUMN domain_events.event_type IS 'Type of event (e.g., AppointmentCreated, AppointmentRescheduled)';
COMMENT ON COLUMN domain_events.event_data IS 'JSON payload containing event data';
COMMENT ON COLUMN domain_events.occurred_on IS 'Timestamp when the event occurred in the domain';
COMMENT ON COLUMN domain_events.stored_on IS 'Timestamp when the event was persisted to the store';