# Code Review: `knowledge` Module

## Overall Assessment

The knowledge module is **well-architected production-quality code** with clean hexagonal architecture, strong domain modeling, and comprehensive test coverage (~2,800 lines of tests across 14 classes). The SOLID principles are followed consistently. Below are the findings grouped by severity.

---

## HIGH — Should Fix

### 1. `getActiveKnowledgeEntries()` loads entire table into memory
**File:** `application/KnowledgeManagementService.java:231`
```java
return knowledgeRepository.findAll().stream()
    .filter(entry -> entry.getTenantId().value().equals(tenantId.value()))
    .filter(KnowledgeEntry::isActive)
    .toList();
```
**Problem:** `findAll()` fetches every row from `knowledge_entries` across all tenants, then filters in-memory. With N tenants and M entries each, every call loads N*M rows to return M.

**Fix:** Add a repository method:
```java
List<KnowledgeEntry> findByTenantIdAndIsActiveTrue(UUID tenantId);
```
The `idx_knowledge_tenant_active` index already exists for this exact query.

### 2. Circuit breaker can get stuck in HALF_OPEN indefinitely
**File:** `infrastructure/openai/OpenAICircuitBreaker.java:121-122`

In HALF_OPEN state, `allowRequest()` returns `true` for **every** call, not just one probe request. If the probe fails, the circuit goes back to OPEN (good), but while in HALF_OPEN, all concurrent requests are allowed through — defeating the purpose of the pattern.

**Fix:** Use an `AtomicBoolean halfOpenProbeInFlight` to allow only one request through in HALF_OPEN. All other concurrent callers should be rejected until the probe completes.

---

## MEDIUM — Worth Fixing

### 3. `@Array(length = 1536)` hardcodes embedding dimensions
**File:** `domain/KnowledgeEntry.java:45-46`
```java
@JdbcTypeCode(SqlTypes.VECTOR)
@Array(length = 1536)
private float[] embeddingVector;
```
**Problem:** If switching to local embeddings (768 or 1024 dims), this annotation will mismatch. Hibernate uses this for DDL generation; at runtime pgvector handles variable-length vectors, so this works today but is misleading and could cause issues in schema validation mode.

**Fix:** Either remove the `@Array` annotation (pgvector doesn't need it for correct operation) or make it match the highest supported dimension.

### 4. Broad `catch (Exception e)` in create/update flows
**File:** `application/KnowledgeManagementService.java:100,176`

Catching `Exception` indiscriminately hides programming errors (NPE, ClassCastException) as business failures returned via `Result.failure()`. These should fail fast.

**Fix:** Catch specific exceptions (`ValidationException`, `DataAccessException`) and let unexpected errors propagate.

### 5. `bulkImport` failure count can be wrong
**File:** `application/KnowledgeManagementService.java:393-394`
```java
int failureCount = totalRequested - successCount;
```
**Problem:** When individual embedding generation fails in the fallback path (line 368), an error is added but the entry is still saved in Phase 3. This means `successCount` increments for entries that have embedding errors — but those errors are also counted in `failureCount` via `totalRequested - successCount`. The actual issue: entries with embedding failures added to the `errors` list are NOT excluded from the save loop, so `failureCount` could be less than `errors.size()`.

**Fix:** Either skip saving entries with embedding errors, or calculate `failureCount = errors.size()` and `successCount = totalRequested - failureCount`.

### 6. `EmbeddingService` deprecated methods add unnecessary API surface
**File:** `domain/EmbeddingService.java:49-68`

Two `@Deprecated` default methods exist for backward compatibility. If nothing in the codebase calls them, they should be removed to keep the interface clean.

---

## LOW — Nice to Have

### 7. `KnowledgeEntry.setEmbedding(Embedding)` (1-arg) doesn't track model name
**File:** `domain/KnowledgeEntry.java:116-119`

The 1-arg `setEmbedding` sets the vector but leaves `embeddingModel` and `embeddingDimensions` as null/stale. This is confusing — a caller might set an embedding and later find no model name. Consider removing this overload or deprecating it.

### 8. `findSimilarEntries` hardcodes `maxResults = 10`
**File:** `application/KnowledgeSearchServiceImpl.java:178`
```java
List<KnowledgeSearchResult> results = semanticSearch(
    tenantId, entry.getEmbedding(), 10, similarityThreshold);
```
This should be a parameter or constant, not a magic number.

### 9. Missing `@Transactional(readOnly = true)` on `getKnowledgeEntry`
**File:** `application/KnowledgeManagementService.java:212`

Already has `@Transactional(readOnly = true)` — this is correct. However, `getActiveKnowledgeEntries` at line 230 also has it, which is good.

### 10. `TenantEmbeddingRateLimiter` is in the `openai` package
**File:** `infrastructure/openai/TenantEmbeddingRateLimiter.java`

This rate limiter is provider-agnostic — it's injected as `Optional<TenantEmbeddingRateLimiter>` in `KnowledgeManagementService` regardless of provider. It should live in a shared package (e.g., `infrastructure/embedding/`) rather than the OpenAI-specific package.

---

## Strengths

- **Domain model:** Immutable value objects (`Embedding`, `KnowledgeCategory`), rich aggregate root with validation
- **Error handling:** `Result<T>` monad pattern avoids checked exceptions; graceful embedding fallbacks
- **Search architecture:** pgvector semantic search + PostgreSQL FTS + ILIKE fallback chain is robust
- **Provider abstraction:** Clean `@ConditionalOnProperty` switching between OpenAI and local (Ollama)
- **Thread safety:** Circuit breaker uses `AtomicReference`/`AtomicInteger`, rate limiter uses Caffeine + Bucket4j
- **Test coverage:** Domain, application, infrastructure, and integration layers all covered
- **Connection pooling:** Both HTTP clients use Apache HC5 with proper idle eviction

---

## Recommended Fix Order

1. **#1** — `getActiveKnowledgeEntries` query (1-line fix, prevents production perf issue)
2. **#2** — Circuit breaker HALF_OPEN probe limiting (correctness bug)
3. **#5** — Bulk import failure count consistency
4. **#3** — `@Array(length)` annotation
5. **#4** — Narrow exception catches
6. **#6-#10** — Low priority cleanup
