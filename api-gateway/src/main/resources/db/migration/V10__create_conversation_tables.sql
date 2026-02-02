-- Migration V10: Conversation Tables (Conversation Domain)
-- Description: Creates conversations table for managing conversation state and history

-- Create conversations table
CREATE TABLE conversations (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL,
    caller_id VARCHAR(20) NOT NULL,
    state VARCHAR(50) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    ended_at TIMESTAMP
);

-- Create audit table for state transitions
CREATE TABLE conversation_state_transitions (
    id BIGSERIAL PRIMARY KEY,
    conversation_id UUID NOT NULL,
    tenant_id UUID NOT NULL,
    from_state VARCHAR(50) NOT NULL,
    to_state VARCHAR(50) NOT NULL,
    transitioned_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Indexes for conversations table
CREATE INDEX idx_conversations_tenant_id ON conversations(tenant_id);
CREATE INDEX idx_conversations_tenant_caller ON conversations(tenant_id, caller_id);
CREATE INDEX idx_conversations_tenant_state ON conversations(tenant_id, state);
CREATE INDEX idx_conversations_tenant_created ON conversations(tenant_id, created_at DESC);
CREATE INDEX idx_conversations_active ON conversations(tenant_id, ended_at) WHERE ended_at IS NULL;

-- Indexes for audit table
CREATE INDEX idx_transitions_conversation ON conversation_state_transitions(conversation_id);
CREATE INDEX idx_transitions_tenant ON conversation_state_transitions(tenant_id);
CREATE INDEX idx_transitions_time ON conversation_state_transitions(transitioned_at DESC);

-- Table comments
COMMENT ON TABLE conversations IS 'Conversation state and history managed by the conversation module';
COMMENT ON COLUMN conversations.tenant_id IS 'Tenant identifier for multi-tenant isolation';
COMMENT ON COLUMN conversations.caller_id IS 'Phone number in E.164 format (+48123456789)';
COMMENT ON COLUMN conversations.state IS 'Conversation state: GREETING, INFO_QUERY, SLOT_FILLING, CONFIRMATION, ESCALATION, GOODBYE';
COMMENT ON COLUMN conversations.ended_at IS 'Timestamp when conversation ended (state = GOODBYE)';

COMMENT ON TABLE conversation_state_transitions IS 'Audit log of all conversation state transitions';
COMMENT ON COLUMN conversation_state_transitions.conversation_id IS 'Reference to the parent conversation';
COMMENT ON COLUMN conversation_state_transitions.tenant_id IS 'Tenant identifier (denormalized for query performance)';
COMMENT ON COLUMN conversation_state_transitions.from_state IS 'Previous conversation state';
COMMENT ON COLUMN conversation_state_transitions.to_state IS 'New conversation state after transition';
