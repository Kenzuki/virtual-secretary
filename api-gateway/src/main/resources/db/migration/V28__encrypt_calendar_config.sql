-- Change calendar_config from JSONB to TEXT for AES-256-GCM encrypted data.
-- Existing plaintext JSONB rows are purged; tenants must reconfigure their
-- calendar integration (same precedent as V24 for oauth_tokens).
ALTER TABLE tenants ALTER COLUMN calendar_config TYPE TEXT USING NULL;

UPDATE tenants SET calendar_config = NULL WHERE calendar_config IS NOT NULL;

COMMENT ON COLUMN tenants.calendar_config IS
  'AES-256-GCM encrypted CalendarIntegration JSON (Base64(IV || ciphertext+tag)), nullable';
