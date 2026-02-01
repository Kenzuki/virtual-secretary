-- OAuth Tokens table for calendar integrations
CREATE TABLE oauth_tokens (
    id BIGSERIAL PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    provider VARCHAR(50) NOT NULL,
    access_token VARCHAR(2048) NOT NULL,
    refresh_token VARCHAR(2048),
    expires_at TIMESTAMP NOT NULL,
    scope VARCHAR(500),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT oauth_tokens_tenant_provider_unique UNIQUE (tenant_id, provider)
);

-- Indexes for performance
CREATE INDEX idx_oauth_tokens_tenant_id ON oauth_tokens(tenant_id);
CREATE INDEX idx_oauth_tokens_tenant_provider ON oauth_tokens(tenant_id, provider);
CREATE INDEX idx_oauth_tokens_expires_at ON oauth_tokens(expires_at);

-- Comments for documentation
COMMENT ON TABLE oauth_tokens IS 'OAuth 2.0 tokens for calendar provider integrations';
COMMENT ON COLUMN oauth_tokens.provider IS 'Calendar provider: GOOGLE_CALENDAR, MICROSOFT_365, OUTLOOK';
COMMENT ON COLUMN oauth_tokens.access_token IS 'Short-lived access token for API calls';
COMMENT ON COLUMN oauth_tokens.refresh_token IS 'Long-lived refresh token for obtaining new access tokens';
COMMENT ON COLUMN oauth_tokens.expires_at IS 'Access token expiration timestamp';
COMMENT ON COLUMN oauth_tokens.scope IS 'OAuth scopes granted by the user';
