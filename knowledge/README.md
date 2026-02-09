# Knowledge Module

Semantic search and knowledge base management with vector embeddings.

## Key Features (Etap 9.3)

### Semantic Search

Implements two-tier search strategy:
1. **Primary:** Semantic search using embeddings (vector similarity)
2. **Fallback:** Text search when semantic search fails or returns no results

### Embedding Providers

**EmbeddingService** - Interface for generating text embeddings:
```java
public interface EmbeddingService {
    Result<Embedding> generateEmbedding(String text);
    Result<Embedding[]> generateEmbeddings(String[] texts);
    int getEmbeddingDimensions();  // 384, 768, 1024, 1536, or 3072
    String getModelName();
}
```

**Provider Selection** - Configurable via `embedding.provider`:

1. **OpenAI** (default):
   - Models: `text-embedding-3-small` (1536 dims) or `text-embedding-3-large` (3072 dims)
   - Endpoint: `https://api.openai.com/v1/embeddings`
   - Latency: 200-500ms
   - Cost: $0.00002/token

2. **Local** (Ollama):
   - Models: `mxbai-embed-large` (1024 dims), `nomic-embed-text` (768 dims), `multilingual-e5-base` (768 dims)
   - Endpoint: Local Ollama service
   - Latency: 50-200ms
   - Cost: Free (after setup)
   - Multilingual: `multilingual-e5-base` supports 100+ languages
   - See [Local Embeddings Guide](../docs/local-embeddings-guide.md) for setup instructions

**KnowledgeSearchService** - Domain service for searching knowledge base:
```java
List<KnowledgeSearchResult> semanticSearch(
    TenantId tenantId,
    Embedding queryEmbedding,
    int maxResults,
    double similarityThreshold  // default: 0.6
);

List<KnowledgeEntry> textSearch(
    TenantId tenantId,
    String searchText,
    int maxResults
);
```

### Configuration

**OpenAI Provider:**
```yaml
embedding:
  provider: OPENAI  # Default

ai:
  openai:
    api-key: ${OPENAI_API_KEY}
    embedding-model: text-embedding-3-small
```

**Local Provider (Ollama):**
```yaml
embedding:
  provider: LOCAL

  local:
    api-url: http://ollama:11434
    model-name: mxbai-embed-large
    dimensions: 1024
```

Environment variables:
```bash
# For OpenAI
export OPENAI_API_KEY="sk-..."

# For Local
export EMBEDDING_PROVIDER=LOCAL
export OLLAMA_EMBEDDING_MODEL=mxbai-embed-large
export OLLAMA_EMBEDDING_DIMENSIONS=1024
```

### Search Strategy in LookupFAQAction

```java
// 1. Try semantic search
List<KnowledgeSearchResult> results = performSemanticSearch(tenantId, query);
if (!results.isEmpty() && results.get(0).similarityScore() >= 0.6) {
    return ActionResult.success(
        results.get(0).entry().getAnswer(),
        Map.of("searchMethod", "semantic", "similarityScore", score)
    );
}

// 2. Fallback to text search
List<KnowledgeEntry> textResults = knowledgeSearchService.textSearch(
    tenantId, query, MAX_RESULTS
);
return bestMatch(textResults, Map.of("searchMethod", "text"));
```

### Database Schema

```sql
CREATE TABLE knowledge_entries (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL,
    question TEXT NOT NULL,
    answer TEXT NOT NULL,
    category VARCHAR(100),
    embedding vector(1536),  -- pgvector extension, supports multiple dimensions
    embedding_model VARCHAR(100),  -- Tracks model used (e.g., "mxbai-embed-large")
    embedding_dimensions INTEGER,  -- Tracks vector size (384, 768, 1024, 1536, 3072)
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

-- Dimension-specific HNSW indexes for optimal performance
CREATE INDEX ON knowledge_entries USING hnsw (embedding vector_cosine_ops)
WHERE embedding_dimensions = 1024;  -- One index per dimension
```

### Similarity Thresholds

- **High confidence:** ≥ 0.8 (use answer directly)
- **Medium confidence:** 0.6 - 0.8 (use with qualifier)
- **Low confidence:** < 0.6 (fallback to text search)

### Example Usage

```java
// Generate embedding
Result<Embedding> embeddingResult = embeddingService
    .generateEmbedding("What are your hours?");

// Semantic search
List<KnowledgeSearchResult> results = knowledgeSearchService
    .semanticSearch(tenantId, embedding, 5, 0.6);

// Best match
if (!results.isEmpty()) {
    KnowledgeSearchResult best = results.get(0);
    System.out.println("Answer: " + best.entry().getAnswer());
    System.out.println("Confidence: " + best.similarityScore());
}
```

### Error Handling

```java
Result<Embedding> result = embeddingService.generateEmbedding(text);
if (result.isFailure()) {
    logger.warn("Embedding generation failed: {}", result.getError());
    // Fallback to text search
}
```

## Testing

- **OpenAIEmbeddingServiceTest** - Unit tests with mocked HTTP client
- **LookupFAQActionTest** - Tests semantic search with fallback (15 tests)

## Dependencies

- OpenAI Java SDK (or RestTemplate for direct API calls)
- PostgreSQL with pgvector extension
- Spring Data JPA

## Future Enhancements

- Batch embedding generation for knowledge base updates
- Caching of frequently searched embeddings
- A/B testing of different embedding models
- Hybrid search (semantic + keyword + filters)
- Multi-language support with translation
