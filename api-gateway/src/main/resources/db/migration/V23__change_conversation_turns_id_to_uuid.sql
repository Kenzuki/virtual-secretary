-- V23: Change conversation_turns.id from BIGSERIAL to UUID
-- Aligns Turn entity with project convention (all entities use UUID primary keys)

-- Drop the existing primary key and column
ALTER TABLE conversation_turns DROP COLUMN id;

-- Add UUID id column as primary key with default generation
ALTER TABLE conversation_turns ADD COLUMN id UUID NOT NULL DEFAULT gen_random_uuid();
ALTER TABLE conversation_turns ADD PRIMARY KEY (id);
