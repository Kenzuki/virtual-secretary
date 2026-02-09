# Knowledge Module: Embedding Integration Fix

## Context

Knowledge entries created via the API never have embeddings assigned. The entire infrastructure exists — `OpenAIEmbeddingService`, pgvector schema with HNSW indexes, `KnowledgeEntry.setEmbedding()`, and the `semanticSearch()` repository query — but `KnowledgeManagementService` never calls `EmbeddingService.generateEmbedding()` during create or update. This means:

- **Semantic search always returns empty results** (all entries have `embeddingVector = null`)
- **`LookupFAQAction` in conversation module** always falls back to text search
- **`GET /{id}/similar` endpoint** always returns empty (checks `hasEmbedding()`)
- **No semantic search API endpoint** exists (`SearchKnowledgeRequest` DTO is defined but unused)
- **Response DTO** doesn't expose embedding status

## Plan

### 1. Wire EmbeddingService into KnowledgeManagementService

**File:** `knowledge/src/main/java/.../application/KnowledgeManagementService.java`

- Inject `EmbeddingService` via constructor
- In `createKnowledgeEntry()` — after creating the entity, generate embedding from `question + " " + answer`, call `entry.setEmbedding(embedding)`, then save
- **Graceful fallback:** If embedding generation fails, log a warning and save the entry without embedding (entry is still useful for text search). Do NOT fail the entire create operation.

### 2. Regenerate embedding on update

**File:** `knowledge/src/main/java/.../application/KnowledgeManagementService.java`

- In `updateKnowledgeEntry()` — after applying updates via mapper, check if question or answer was modified (compare old vs new values before updating)
- If content changed, regenerate embedding with the new `question + " " + answer` text
- Same graceful fallback as create — don't fail the update if embedding fails

### 3. Batch embeddings for bulk import

**File:** `knowledge/src/main/java/.../application/KnowledgeManagementService.java`

- In `bulkImport()` — after creating all entries, collect their texts and use `EmbeddingService.generateEmbeddings()` batch API for efficiency
- Assign embeddings to entries and save
- If batch fails, fall back to individual embedding generation per entry (or skip embeddings gracefully)

### 4. Add semantic search endpoint

**File:** `api-gateway/src/main/java/.../api/knowledge/KnowledgeController.java`

- Add `POST /api/knowledge/semantic-search` endpoint using the existing `SearchKnowledgeRequest` DTO
- Inject `EmbeddingService` into controller
- Flow: generate query embedding → call `knowledgeSearchService.semanticSearch()` → map results to `KnowledgeSearchResultResponse`
- Return empty list (not error) if embedding generation fails

### 5. Add `hasEmbedding` to response DTO

**Files:**
- `knowledge/src/main/java/.../api/dto/KnowledgeEntryResponse.java` — add `boolean hasEmbedding` field
- `knowledge/src/main/java/.../api/mapper/KnowledgeMapper.java` — populate from `entry.hasEmbedding()`

This lets API clients know which entries are semantically searchable.

### 6. Unit tests

**File:** `knowledge/src/test/java/.../application/KnowledgeManagementServiceTest.java` (new)

- Test embedding generation on create (mock EmbeddingService)
- Test graceful fallback when embedding generation fails on create
- Test embedding regeneration on update when content changes
- Test no regeneration when only category/metadata changes
- Test bulk import with batch embeddings

**File:** Update existing `KnowledgeSearchServiceImplTest.java` if needed

## Files to Modify

| File | Change |
|------|--------|
| `knowledge/.../application/KnowledgeManagementService.java` | Inject EmbeddingService, add embedding generation to create/update/bulk |
| `api-gateway/.../api/knowledge/KnowledgeController.java` | Add semantic search endpoint |
| `knowledge/.../api/dto/KnowledgeEntryResponse.java` | Add `hasEmbedding` field |
| `knowledge/.../api/mapper/KnowledgeMapper.java` | Map `hasEmbedding` from entity |

## Files to Create

| File | Purpose |
|------|---------|
| `knowledge/.../application/KnowledgeManagementServiceTest.java` | Unit tests for embedding integration |

## Existing Code to Reuse

- `EmbeddingService.generateEmbedding(String text)` — already implemented in `OpenAIEmbeddingService`
- `EmbeddingService.generateEmbeddings(String[] texts)` — batch API, already implemented
- `KnowledgeEntry.setEmbedding(Embedding)` — already exists
- `KnowledgeEntry.hasEmbedding()` — already exists
- `SearchKnowledgeRequest` DTO — already defined with `query`, `maxResults`, `similarityThreshold`
- `KnowledgeSearchService.semanticSearch()` — already implemented in `KnowledgeSearchServiceImpl`
- `KnowledgeMapper.toSearchResultResponse()` — already maps results with confidence levels

## Verification

1. Run existing tests: `./gradlew :knowledge:test` — all 59 tests should still pass
2. Run new `KnowledgeManagementServiceTest` — verify embedding integration
3. Run full build: `./gradlew build` — ensure compilation
4. Manual verification: Create a knowledge entry via API, verify `hasEmbedding: true` in response
