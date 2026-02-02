-- V11: Add conversation turns table and slot tracking columns
-- Stage 5.2: Turn history and slot-filling capabilities

-- Create conversation_turns table
CREATE TABLE conversation_turns (
    id BIGSERIAL PRIMARY KEY,
    conversation_id UUID NOT NULL,
    tenant_id UUID NOT NULL,
    sequence_number INT NOT NULL,
    role VARCHAR(20) NOT NULL CHECK (role IN ('USER', 'ASSISTANT')),
    content TEXT NOT NULL,
    intent_type VARCHAR(50),
    intent_description TEXT,
    extracted_slots JSONB DEFAULT '{}',
    confidence_score NUMERIC(4, 3),
    timestamp TIMESTAMP NOT NULL,

    -- Constraints
    CONSTRAINT fk_conversation_turns_conversation
        FOREIGN KEY (conversation_id)
        REFERENCES conversations(id)
        ON DELETE CASCADE,

    CONSTRAINT unique_conversation_sequence
        UNIQUE (conversation_id, sequence_number)
);

-- Create indexes for conversation_turns
CREATE INDEX idx_turn_conversation ON conversation_turns(conversation_id);
CREATE INDEX idx_turn_tenant ON conversation_turns(tenant_id);
CREATE INDEX idx_turn_timestamp ON conversation_turns(timestamp DESC);
CREATE INDEX idx_turn_intent_type ON conversation_turns(intent_type) WHERE intent_type IS NOT NULL;

-- GIN index for JSONB slot queries
CREATE INDEX idx_turn_extracted_slots_gin ON conversation_turns USING GIN (extracted_slots);

-- Add slot tracking columns to conversations table
ALTER TABLE conversations
    ADD COLUMN accumulated_slots JSONB DEFAULT '{}',
    ADD COLUMN current_intent_type VARCHAR(50);

-- GIN index for accumulated slots
CREATE INDEX idx_conversation_accumulated_slots_gin ON conversations USING GIN (accumulated_slots);

-- Comments for documentation
COMMENT ON TABLE conversation_turns IS 'Stores individual turns (messages) in a conversation for turn history tracking';
COMMENT ON COLUMN conversation_turns.sequence_number IS 'Sequential turn number within the conversation, starting from 0';
COMMENT ON COLUMN conversation_turns.role IS 'USER for customer utterance, ASSISTANT for AI response';
COMMENT ON COLUMN conversation_turns.intent_type IS 'Detected intent for user turns (null for assistant turns)';
COMMENT ON COLUMN conversation_turns.extracted_slots IS 'JSONB map of slots extracted from this specific turn';
COMMENT ON COLUMN conversation_turns.confidence_score IS 'Intent recognition confidence (0.0 to 1.0)';
COMMENT ON COLUMN conversations.accumulated_slots IS 'JSONB map of all slots collected across the conversation';
COMMENT ON COLUMN conversations.current_intent_type IS 'The current active intent in the conversation';
