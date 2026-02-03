-- Migration: Add token usage tracking for Claude API calls
-- This table stores token consumption for billing and analytics purposes

CREATE TABLE conversation_token_usage (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    conversation_id UUID REFERENCES conversations(id) ON DELETE SET NULL,
    prompt_tokens INT NOT NULL,
    completion_tokens INT NOT NULL,
    total_tokens INT NOT NULL,
    model_name VARCHAR(100) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),

    CONSTRAINT token_usage_positive_tokens CHECK (
        prompt_tokens >= 0 AND
        completion_tokens >= 0 AND
        total_tokens >= 0
    )
);

-- Index for tenant-based queries (billing/analytics)
CREATE INDEX idx_token_usage_tenant_created ON conversation_token_usage(tenant_id, created_at DESC);

-- Index for conversation-based queries (per-conversation analytics)
CREATE INDEX idx_token_usage_conversation ON conversation_token_usage(conversation_id);

-- Index for time-based queries (reporting)
CREATE INDEX idx_token_usage_created ON conversation_token_usage(created_at DESC);

-- Comment the table
COMMENT ON TABLE conversation_token_usage IS 'Tracks Claude API token usage for billing and analytics';
COMMENT ON COLUMN conversation_token_usage.prompt_tokens IS 'Number of tokens in the input/prompt';
COMMENT ON COLUMN conversation_token_usage.completion_tokens IS 'Number of tokens in the output/completion';
COMMENT ON COLUMN conversation_token_usage.total_tokens IS 'Total tokens consumed (prompt + completion)';
COMMENT ON COLUMN conversation_token_usage.model_name IS 'Claude model used (e.g., claude-3-5-sonnet-20241022)';
