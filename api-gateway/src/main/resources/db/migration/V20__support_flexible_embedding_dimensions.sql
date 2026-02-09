-- Add columns for tracking embedding model and dimensions
-- Enables mixed embeddings from different providers (OpenAI, local models)

-- Add embedding model name column
ALTER TABLE knowledge_entries
ADD COLUMN embedding_model VARCHAR(100);

-- Add embedding dimensions column
ALTER TABLE knowledge_entries
ADD COLUMN embedding_dimensions INTEGER;

-- Update existing rows with OpenAI defaults
UPDATE knowledge_entries
SET embedding_model = 'text-embedding-3-small',
    embedding_dimensions = 1536
WHERE embedding IS NOT NULL;

-- Create dimension-specific HNSW indexes for optimal performance
-- Each index is optimized for a specific embedding dimension
-- Note: CONCURRENTLY removed to allow transactional migration (acceptable during initial setup)

-- OpenAI text-embedding-3-small (1536 dimensions)
CREATE INDEX IF NOT EXISTS idx_knowledge_entries_embedding_1536_hnsw
ON knowledge_entries
USING hnsw (embedding vector_cosine_ops)
WITH (m = 16, ef_construction = 64)
WHERE embedding IS NOT NULL AND embedding_dimensions = 1536;

-- Local models: nomic-embed-text (768 dimensions)
CREATE INDEX IF NOT EXISTS idx_knowledge_entries_embedding_768_hnsw
ON knowledge_entries
USING hnsw (embedding vector_cosine_ops)
WITH (m = 16, ef_construction = 64)
WHERE embedding IS NOT NULL AND embedding_dimensions = 768;

-- Local models: mxbai-embed-large (1024 dimensions)
CREATE INDEX IF NOT EXISTS idx_knowledge_entries_embedding_1024_hnsw
ON knowledge_entries
USING hnsw (embedding vector_cosine_ops)
WITH (m = 16, ef_construction = 64)
WHERE embedding IS NOT NULL AND embedding_dimensions = 1024;

-- Local models: all-minilm (384 dimensions)
CREATE INDEX IF NOT EXISTS idx_knowledge_entries_embedding_384_hnsw
ON knowledge_entries
USING hnsw (embedding vector_cosine_ops)
WITH (m = 16, ef_construction = 64)
WHERE embedding IS NOT NULL AND embedding_dimensions = 384;

-- OpenAI text-embedding-3-large (3072 dimensions)
CREATE INDEX IF NOT EXISTS idx_knowledge_entries_embedding_3072_hnsw
ON knowledge_entries
USING hnsw (embedding vector_cosine_ops)
WITH (m = 16, ef_construction = 64)
WHERE embedding IS NOT NULL AND embedding_dimensions = 3072;

-- Drop old generic index (replaced by dimension-specific indexes)
DROP INDEX IF EXISTS idx_knowledge_entries_embedding_hnsw;

-- Add comments for documentation
COMMENT ON COLUMN knowledge_entries.embedding_model IS 'Name of the model that generated the embedding (e.g., text-embedding-3-small, mxbai-embed-large)';
COMMENT ON COLUMN knowledge_entries.embedding_dimensions IS 'Dimensions of the embedding vector (e.g., 384, 768, 1024, 1536, 3072)';
