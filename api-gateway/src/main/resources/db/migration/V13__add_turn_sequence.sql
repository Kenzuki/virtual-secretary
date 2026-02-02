-- V13: Add turn_sequence column to conversations table
-- Tracks the next turn sequence number for each conversation

ALTER TABLE conversations
    ADD COLUMN turn_sequence INT NOT NULL DEFAULT 0;

COMMENT ON COLUMN conversations.turn_sequence IS 'Counter for the next turn sequence number in this conversation';
