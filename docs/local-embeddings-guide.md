# Local Embedding Models Guide

## Overview

Virtual Secretary supports both OpenAI and local open-source embedding models for the knowledge module. This guide explains how to set up and use local embedding models deployed via Ollama.

## Benefits of Local Embeddings

- **Cost Reduction**: No per-token API fees (free after initial hardware investment)
- **Lower Latency**: 50-200ms vs 200-500ms for OpenAI API calls
- **Privacy**: All inference runs on-premise without external API dependencies
- **Flexibility**: Switch between multiple models based on use case

## Supported Models

| Model | Dimensions | MTEB Score | Use Case |
|-------|------------|------------|----------|
| mxbai-embed-large | 1024 | 64.7 | **Recommended** - Best balance of quality and speed |
| nomic-embed-text | 768 | 62.4 | Good quality, faster inference |
| multilingual-e5-base | 768 | ~64 | Multilingual support (100+ languages) |
| all-minilm | 384 | N/A | Fastest, smallest footprint |

## Setup Instructions

### 1. Start Ollama Service

```bash
# Start Docker Compose with Ollama
docker-compose up -d

# Wait for Ollama to be ready
docker-compose logs -f ollama
```

### 2. Pull Embedding Models

```bash
# Run setup script to pull models
./scripts/setup-ollama-models.sh
```

This script pulls:
- `mxbai-embed-large` (1024 dims) - Recommended for English
- `nomic-embed-text` (768 dims) - Balanced performance
- `multilingual-e5-base` (768 dims) - Multilingual support

### 3. Configure Application

Update your environment variables or `.env` file:

```bash
# Switch to local embeddings
EMBEDDING_PROVIDER=LOCAL

# Ollama configuration
OLLAMA_API_URL=http://ollama:11434
OLLAMA_EMBEDDING_MODEL=mxbai-embed-large
OLLAMA_EMBEDDING_DIMENSIONS=1024
```

### 4. Restart Application

```bash
# Restart to apply configuration
docker-compose restart api-gateway

# Verify local embeddings active
curl http://localhost:8080/actuator/health
```

## Switching Models

To use a different model:

```bash
# Switch to nomic-embed-text (768 dimensions)
OLLAMA_EMBEDDING_MODEL=nomic-embed-text
OLLAMA_EMBEDDING_DIMENSIONS=768

# OR: Switch to multilingual-e5-base for multilingual support
OLLAMA_EMBEDDING_MODEL=multilingual-e5-base
OLLAMA_EMBEDDING_DIMENSIONS=768

# Restart application
docker-compose restart api-gateway
```

## Migration Strategy

### Gradual Migration (Recommended)

Existing knowledge entries keep their OpenAI embeddings. New and updated entries automatically use local embeddings.

**Pros:**
- Zero downtime
- No immediate re-embedding cost
- Natural migration over time

**Cons:**
- Mixed embeddings in database temporarily

### Manual Re-embedding (Optional)

To immediately re-embed all entries:

1. Create a bulk re-embedding endpoint (not yet implemented)
2. Call endpoint for each tenant
3. Monitor progress via logs

**Note:** This feature is not yet implemented but can be added if needed.

## Database Schema

New columns added to `knowledge_entries`:

- `embedding_model` (VARCHAR 100): Tracks which model generated the embedding
- `embedding_dimensions` (INTEGER): Tracks vector size

Dimension-specific HNSW indexes created for optimal search performance:
- `idx_knowledge_entries_embedding_384_hnsw`
- `idx_knowledge_entries_embedding_768_hnsw`
- `idx_knowledge_entries_embedding_1024_hnsw`
- `idx_knowledge_entries_embedding_1536_hnsw` (OpenAI)
- `idx_knowledge_entries_embedding_3072_hnsw` (OpenAI large)

## Health Monitoring

### Application Logs

Monitor embedding generation via application logs:

```bash
# View real-time logs
docker-compose logs -f api-gateway | grep -i embedding

# Check for errors
docker-compose logs api-gateway | grep -i "failed to generate"
```

### Ollama Service Health

Check Ollama directly:

```bash
# Verify Ollama is running
curl http://localhost:11434/api/tags

# Check available models
docker exec virtual-secretary-ollama ollama list
```

**Note:** Spring Boot Actuator health indicator for Ollama can be added as a future enhancement.

## Performance Comparison

| Metric | OpenAI | Local (mxbai) |
|--------|--------|---------------|
| Latency | 200-500ms | 50-200ms |
| Cost | $0.00002/token | $0 (after setup) |
| Quality (MTEB) | ~62 | 64.7 |
| Requires Internet | Yes | No |

## Troubleshooting

### Ollama Service Not Starting

```bash
# Check Ollama logs
docker-compose logs ollama

# Verify health endpoint
curl http://localhost:11434/api/tags
```

### Model Not Found

```bash
# List available models
docker exec virtual-secretary-ollama ollama list

# Pull model manually
docker exec virtual-secretary-ollama ollama pull mxbai-embed-large
```

### Embedding Dimension Mismatch

Error: `Embedding dimension mismatch: expected 1024, got 768`

**Fix:** Ensure `OLLAMA_EMBEDDING_DIMENSIONS` matches your model:
- mxbai-embed-large: 1024
- nomic-embed-text: 768
- all-minilm: 384

### Health Check Failing

```bash
# Check Ollama is reachable from app container
docker-compose exec api-gateway curl http://ollama:11434/api/tags

# Verify network connectivity
docker network inspect virtual-secretary-network
```

## Rollback to OpenAI

To revert to OpenAI embeddings:

```bash
# Set provider back to OpenAI
EMBEDDING_PROVIDER=OPENAI

# Ensure API key is set
OPENAI_API_KEY=sk-...

# Restart application
docker-compose restart api-gateway
```

Existing local embeddings remain searchable alongside OpenAI embeddings.

## Architecture Details

### Component Structure

```
EmbeddingService (interface)
├── OpenAIEmbeddingService (@ConditionalOnProperty: OPENAI)
└── LocalEmbeddingService (@ConditionalOnProperty: LOCAL)
    └── OllamaEmbeddingClient (HTTP client)
```

### Request Flow

1. Application service calls `embeddingService.generateEmbedding(text)`
2. Spring injects active provider based on `embedding.provider` config
3. Local provider calls Ollama HTTP API
4. Response vector validated against configured dimensions
5. Embedding saved with metadata (model name, dimensions)

### Error Handling

- Graceful failures: Knowledge entries saved without embeddings if generation fails
- Logs warnings for embedding failures
- Health indicator monitors Ollama availability
- Automatic retry on transient errors (future enhancement)

## Configuration Reference

### application.yml

```yaml
embedding:
  provider: LOCAL  # OPENAI or LOCAL

  local:
    api-url: http://ollama:11434
    model-name: mxbai-embed-large
    dimensions: 1024
    timeout-ms: 30000
    max-batch-size: 32
```

### Environment Variables

```bash
# Provider selection
EMBEDDING_PROVIDER=LOCAL

# Ollama configuration
OLLAMA_API_URL=http://ollama:11434
OLLAMA_EMBEDDING_MODEL=mxbai-embed-large
OLLAMA_EMBEDDING_DIMENSIONS=1024

# OpenAI fallback (when provider=OPENAI)
OPENAI_API_KEY=sk-...
```

## Cost Savings Estimate

For 10,000 knowledge entries (avg 100 tokens each):

**OpenAI Cost:**
- Embedding generation: 1M tokens × $0.00002 = $20
- Monthly updates (20%): $4/month
- Annual: $48/year

**Local Cost:**
- Hardware: $0 (uses existing infrastructure)
- Electricity: ~$5/year (GPU idle power)
- **Savings: ~$43/year per 10k entries**

For larger deployments (100k+ entries), savings can exceed $500/year.

## Next Steps

1. Monitor embedding quality via search relevance metrics
2. Implement automated re-embedding for gradual migration
3. Add dimension-aware search filtering for mixed embeddings
4. Set up Prometheus alerts for Ollama downtime
5. Benchmark performance with production traffic

## Support

For issues or questions:
- Check logs: `docker-compose logs api-gateway`
- Verify Ollama status: `curl http://localhost:11434/api/tags`
- Review health checks: `/actuator/health`
- File issues on GitHub repository
