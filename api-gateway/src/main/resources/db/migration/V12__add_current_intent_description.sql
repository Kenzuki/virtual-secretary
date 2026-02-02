-- V12: Add missing current_intent_description column to conversations table
-- Fixes schema validation error for Intent embeddable

ALTER TABLE conversations
    ADD COLUMN current_intent_description TEXT;

COMMENT ON COLUMN conversations.current_intent_description IS 'Optional description providing context for the current active intent';
