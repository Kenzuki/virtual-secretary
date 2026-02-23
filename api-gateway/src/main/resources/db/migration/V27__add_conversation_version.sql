-- Migration V27: Add optimistic locking version column to conversations
ALTER TABLE conversations
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

COMMENT ON COLUMN conversations.version IS 'JPA optimistic locking version. Incremented on every update to detect concurrent modifications.';
