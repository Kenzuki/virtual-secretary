-- Test schema for conversation module (H2-compatible)
CREATE TABLE IF NOT EXISTS conversations (
    id UUID NOT NULL PRIMARY KEY,
    tenant_id UUID NOT NULL,
    caller_id VARCHAR(20) NOT NULL,
    state VARCHAR(50) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    ended_at TIMESTAMP,
    accumulated_slots TEXT,
    current_intent_type VARCHAR(100),
    current_intent_description VARCHAR(500),
    turn_sequence INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS conversation_turns (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    conversation_id UUID NOT NULL,
    tenant_id UUID NOT NULL,
    sequence_number INTEGER NOT NULL,
    role VARCHAR(20) NOT NULL,
    content TEXT NOT NULL,
    intent_type VARCHAR(100),
    intent_description VARCHAR(500),
    extracted_slots TEXT,
    confidence_score DOUBLE,
    confidence_level VARCHAR(20),
    timestamp TIMESTAMP NOT NULL,
    UNIQUE (conversation_id, sequence_number)
);

CREATE INDEX IF NOT EXISTS idx_turn_conversation ON conversation_turns(conversation_id);
CREATE INDEX IF NOT EXISTS idx_turn_tenant ON conversation_turns(tenant_id);
CREATE INDEX IF NOT EXISTS idx_turn_timestamp ON conversation_turns(timestamp);

CREATE TABLE IF NOT EXISTS token_usages (
    id UUID NOT NULL PRIMARY KEY,
    tenant_id UUID NOT NULL,
    conversation_id UUID,
    input_tokens INTEGER NOT NULL,
    output_tokens INTEGER NOT NULL,
    model VARCHAR(100),
    created_at TIMESTAMP NOT NULL
);
