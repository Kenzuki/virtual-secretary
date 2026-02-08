# Security Audit - Knowledge Module
**Date:** February 8, 2026
**Module:** @knowledge

## 1. Denial of Service (DoS) Risks

### Bulk Import Unbounded Collection
- **Issue:** The `BulkImportRequest` record accepts a `List<CreateKnowledgeEntryRequest>` without a maximum size limit (`@Size(max=...)`).
- **Risk:** A malicious actor could send a payload with tens of thousands of entries. This could cause:
    - Memory exhaustion (OOM)
    - Transaction timeouts blocking database connections
    - Application unavailability

### Wildcard Injection in Text Search
- **Issue:** The `simpleTextSearch` method in `KnowledgeSearchServiceImpl` naively concatenates wildcards without escaping special characters.
    ```java
    String searchPattern = "%" + trimmedText + "%";
    ```
- **Risk:** If a user searches for `"%"`, the query becomes `LIKE '%%%'`.
    - This matches every record in the database, bypassing search specificity.
    - It can trigger expensive Full Table Scans, leading to database performance degradation.

## 2. Data Integrity & Validation

### Unvalidated JSON Metadata
- **Issue:** The `metadata` field is defined as `String` in DTOs but mapped to `jsonb` in the database. There is no pre-validation to ensure the string is valid JSON.
- **Risk:** Passing invalid JSON strings will cause PostgreSQL to throw a `DataException` during the flush/commit phase. This results in unhandled 500 Internal Server Errors rather than appropriate 400 Bad Request responses.

## 3. API & Resource Management

### Missing Rate Limiting / Quota Management
- **Issue:** No safeguards (e.g., Bucket4j, Resilience4j) are visible for the OpenAI Embedding API integration.
- **Risk:** A compromised or malicious tenant could generate excessive embedding requests.
    - This would rapidly drain the project's OpenAI API credits.
    - It could hit OpenAI's rate limits, causing denial of service for legitimate users.

## 4. Recommended Fixes

### Immediate Actions
1.  **Limit Bulk Import:** Add `@Size(max = 100)` (or similar reasonable limit) to the entries list in `BulkImportRequest`.
2.  **Sanitize Search Input:** Escape `%` and `_` characters in `KnowledgeSearchServiceImpl` before creating the `LIKE` pattern.
3.  **Validate Metadata:** Implement a validation annotation `@JsonString` or check JSON validity in the service layer before persistence.

### Long-term Improvements
1.  **Rate Limiting:** Implement token bucket rate limiting for embedding generation per tenant.
2.  **Circuit Breaker:** Ensure the OpenAI integration is wrapped in a circuit breaker to handle API outages gracefully.
