-- Migration V31: Add optimistic locking version column to tenants
ALTER TABLE tenants
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

COMMENT ON COLUMN tenants.version IS 'JPA optimistic locking version. Incremented on every update to detect concurrent modifications.';
