-- V29: Drop the legacy JSONB default from calendar_config (encrypted TEXT column).
--
-- V2 added:  ADD COLUMN calendar_config JSONB DEFAULT '{"provider":"NONE","enabled":false}'::jsonb
-- V28 changed the column type to TEXT (for AES-256-GCM storage) but did not drop the default.
-- After V28 the default is preserved as the plain JSON string '{"provider":"NONE","enabled":false}',
-- which is NOT a valid encrypted value. Any INSERT that omits calendar_config receives this
-- plaintext default, causing EncryptedCalendarIntegrationConverter to fail on load (500 error).
ALTER TABLE tenants ALTER COLUMN calendar_config DROP DEFAULT;
