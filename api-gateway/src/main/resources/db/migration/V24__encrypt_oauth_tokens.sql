-- Widen columns to accommodate AES-256-GCM encrypted + Base64-encoded tokens
ALTER TABLE oauth_tokens ALTER COLUMN access_token TYPE TEXT;
ALTER TABLE oauth_tokens ALTER COLUMN refresh_token TYPE TEXT;

-- Purge existing plaintext tokens; users must re-authenticate.
-- The new EncryptedStringConverter cannot decrypt rows written before this migration.
DELETE FROM oauth_tokens;

-- Update column comments
COMMENT ON COLUMN oauth_tokens.access_token IS
  'AES-256-GCM encrypted access token (Base64(IV || ciphertext+tag))';
COMMENT ON COLUMN oauth_tokens.refresh_token IS
  'AES-256-GCM encrypted refresh token (Base64(IV || ciphertext+tag)), nullable';
