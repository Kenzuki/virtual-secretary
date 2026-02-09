-- Fix embedding column to support variable dimensions
-- Changes vector(1536) to vector to allow any dimension size
-- Strategy: Rename old column, create new variable-dimension column, copy data, drop old column

-- Step 1: Rename the old fixed-dimension column
ALTER TABLE knowledge_entries RENAME COLUMN embedding TO embedding_old;

-- Step 2: Create new variable-dimension column
ALTER TABLE knowledge_entries ADD COLUMN embedding vector;

-- Step 3: Copy data from old column to new column (if any exists)
UPDATE knowledge_entries SET embedding = embedding_old WHERE embedding_old IS NOT NULL;

-- Step 4: Drop the old column
ALTER TABLE knowledge_entries DROP COLUMN embedding_old;

-- Update column comment to reflect flexibility
COMMENT ON COLUMN knowledge_entries.embedding IS 'Vector embedding for semantic search (variable dimensions based on embedding_model)';