-- Migration V3: Knowledge Entries Table with pgvector Support
-- Description: Creates knowledge_entries table with semantic search capability using pgvector

-- Note: pgvector extension is already enabled in V1__init_schema.sql

-- Create knowledge_entries table
CREATE TABLE knowledge_entries (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    question TEXT NOT NULL,
    answer TEXT NOT NULL,
    category VARCHAR(100) NOT NULL,
    embedding vector(1536),  -- OpenAI text-embedding-ada-002/3-small dimensions
    is_active BOOLEAN NOT NULL DEFAULT true,
    metadata JSONB,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    -- Constraints
    CONSTRAINT knowledge_entries_question_check CHECK (length(question) >= 5 AND length(question) <= 1000),
    CONSTRAINT knowledge_entries_answer_check CHECK (length(answer) >= 5 AND length(answer) <= 5000)
);

-- Standard B-tree indexes for filtering and tenant isolation
CREATE INDEX idx_knowledge_entries_tenant_id ON knowledge_entries(tenant_id);
CREATE INDEX idx_knowledge_entries_tenant_category ON knowledge_entries(tenant_id, category);
CREATE INDEX idx_knowledge_entries_tenant_active ON knowledge_entries(tenant_id, is_active) WHERE is_active = true;

-- HNSW index for semantic similarity search using cosine distance
-- Parameters:
--   m = 16: number of bi-directional links per node (higher = better recall, more memory)
--   ef_construction = 64: size of dynamic candidate list during index construction (higher = better quality, slower build)
-- Operator: vector_cosine_ops for cosine distance (best for normalized embeddings)
-- Partial index: only entries with embeddings (saves space)
CREATE INDEX idx_knowledge_entries_embedding_hnsw ON knowledge_entries
    USING hnsw (embedding vector_cosine_ops)
    WITH (m = 16, ef_construction = 64)
    WHERE embedding IS NOT NULL;

-- Full-text search indexes using PostgreSQL GIN
-- Enables fast text search on questions and answers
CREATE INDEX idx_knowledge_entries_question_fts ON knowledge_entries
    USING GIN (to_tsvector('english', question));

CREATE INDEX idx_knowledge_entries_answer_fts ON knowledge_entries
    USING GIN (to_tsvector('english', answer));

-- Table and column comments for documentation
COMMENT ON TABLE knowledge_entries IS 'Knowledge base entries with semantic search capability using pgvector';
COMMENT ON COLUMN knowledge_entries.id IS 'Unique identifier for the knowledge entry';
COMMENT ON COLUMN knowledge_entries.tenant_id IS 'Reference to the tenant who owns this entry (multi-tenant isolation)';
COMMENT ON COLUMN knowledge_entries.question IS 'The question or topic (5-1000 characters)';
COMMENT ON COLUMN knowledge_entries.answer IS 'The answer or content (5-5000 characters)';
COMMENT ON COLUMN knowledge_entries.category IS 'Category for organizing entries (e.g., GENERAL, TECHNICAL, BUSINESS_RULES)';
COMMENT ON COLUMN knowledge_entries.embedding IS 'Vector embedding for semantic search (1536 dimensions - OpenAI ada-002/3-small)';
COMMENT ON COLUMN knowledge_entries.is_active IS 'Soft delete flag - inactive entries are hidden from search';
COMMENT ON COLUMN knowledge_entries.metadata IS 'Additional metadata in JSON format (tags, source, confidence, etc.)';
COMMENT ON COLUMN knowledge_entries.created_at IS 'Timestamp when the entry was created';
COMMENT ON COLUMN knowledge_entries.updated_at IS 'Timestamp when the entry was last modified';
