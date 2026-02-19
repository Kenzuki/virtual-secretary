-- Test initialization script for Testcontainers
-- Simplified version for testing knowledge module

-- Enable extensions
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS "vector";

-- Minimal tenants table for testing
CREATE TABLE tenants (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    company_name VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Knowledge entries table
CREATE TABLE knowledge_entries (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    question TEXT NOT NULL,
    answer TEXT NOT NULL,
    category VARCHAR(100) NOT NULL,
    embedding vector(1536),
    embedding_model VARCHAR(100),
    embedding_dimensions INT,
    is_active BOOLEAN NOT NULL DEFAULT true,
    metadata JSONB,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT knowledge_entries_question_check CHECK (length(question) >= 5 AND length(question) <= 1000),
    CONSTRAINT knowledge_entries_answer_check CHECK (length(answer) >= 5 AND length(answer) <= 5000)
);

-- Indexes
CREATE INDEX idx_knowledge_entries_tenant_id ON knowledge_entries(tenant_id);
CREATE INDEX idx_knowledge_entries_tenant_category ON knowledge_entries(tenant_id, category);
CREATE INDEX idx_knowledge_entries_tenant_active ON knowledge_entries(tenant_id, is_active) WHERE is_active = true;

CREATE INDEX idx_knowledge_entries_embedding_hnsw ON knowledge_entries
    USING hnsw (embedding vector_cosine_ops)
    WITH (m = 16, ef_construction = 64)
    WHERE embedding IS NOT NULL;

CREATE INDEX idx_knowledge_entries_question_fts ON knowledge_entries
    USING GIN (to_tsvector('english', question));

CREATE INDEX idx_knowledge_entries_answer_fts ON knowledge_entries
    USING GIN (to_tsvector('english', answer));
