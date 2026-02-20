# Code Review: `tenant/` Module

## Output
Save findings to: `/Users/patrykdetko/IdeaProjects/virtual-secretary/docs/security-review-tenant.md`

## Context

Comprehensive review of the tenant module covering domain model, application service, repositories, DTOs, mappers, configuration, and tests. Goal: identify security vulnerabilities, design issues, missing test coverage, and code smells.

---

## Critical Findings (Must Fix)

### 1. Refresh Tokens Stored in Plaintext
**File:** `domain/CalendarIntegration.java`
- OAuth2 refresh tokens persisted as raw JSON in JSONB column with no encryption at rest
- `toString()` masks the value visually but the data is plaintext in DB
- **Fix:** Encrypt with application-level encryption or use a dedicated secrets store

### 2. Tenant Ownership Not Enforced at Service Layer
**File:** `application/TenantService.java`
- Every mutating method (`updateTenant`, `addService`, `setBusinessHours`, etc.) accepts a `TenantId` parameter but never verifies the authenticated principal owns that tenant
- Authenticated user with valid API key can modify another tenant's data by supplying a different UUID
- **Fix:** Add `verifyTenantOwnership(TenantId, Principal)` guard called at the top of each mutating method

### 3. `listTenants()` Has No Authorization
**File:** API gateway `TenantController.java` (line ~126)
- `GET /api/tenants` returns all tenants with no role/authority check
- Any valid API key can enumerate the full tenant list
- **Fix:** Restrict to admin role or return only the authenticated caller's tenant

---

## High Priority Findings

### 4. Potential IDOR on All `{id}` Endpoints
- Tenant UUIDs appear directly in URLs (`/api/tenants/{id}`)
- Without ownership verification (#2 above), this enables insecure direct object reference
- **Fix:** Resolved by fixing #2; additionally consider opaque/signed tokens for IDs

### 5. Missing Unique DB Constraint on `(tenant_id, service_name)`
**File:** `infrastructure/persistence/ServiceRepository.java`
- `existsByTenantIdAndName()` method implies uniqueness intent but no `@UniqueConstraint` on `ServiceDefinition` entity
- Concurrent requests can bypass the application-level check and insert duplicates
- **Fix:** Add `@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"tenant_id", "name"}))` to `ServiceDefinition`

### 6. No Validation on EscalationPolicy Transfer Number
**File:** `domain/EscalationPolicy.java`
- Accepts any non-empty string for `transferToNumber`; no E.164 or regex validation
- Invalid numbers cause silent failures at call-transfer time
- **Fix:** Validate format using regex (e.g., `^\+[1-9]\d{1,14}$`)

### 7. No Pagination on `findAll()`
**File:** `application/TenantService.java`
- `findAll()` loads all tenants with `@EntityGraph` (eager loads all services/business hours)
- Can cause OOM or extreme latency as tenant count grows
- **Fix:** Change to `Page<TenantConfiguration>` with `Pageable` parameter

---

## Medium Priority Findings

### 8. TenantContext ThreadLocal Not Cleared in All Paths
**File:** `application/TenantContext.java`
- Confirm the servlet filter clears context in `finally` block; thread-pool reuse (virtual threads, async tasks) can leak context to unrelated requests
- **Fix:** Ensure `TenantContext.clear()` is called in a `try/finally` in the filter; propagate context explicitly when delegating to async executors

### 9. Repeated Tenant Lookup Pattern
**File:** `application/TenantService.java`
- Every method contains an identical 3-line `Optional → if empty → Result.failure` block
- **Fix:** Extract to a private `loadTenant(TenantId)` method returning `Result<TenantConfiguration>`

### 10. No Optimistic Locking
**File:** `domain/TenantConfiguration.java`
- No `@Version` field; concurrent updates silently overwrite each other
- **Fix:** Add `@Version private long version;` to `TenantConfiguration`

### 11. MapStruct `ReportingPolicy.IGNORE`
**File:** `api/mapper/TenantMapper.java`
- `unmappedTargetPolicy = ReportingPolicy.IGNORE` silently drops new DTO fields
- **Fix:** Change to `ReportingPolicy.WARN` and add explicit mappings for all intentionally ignored fields

### 12. Response DTOs Expose Sensitive Fields
- `TenantConfigurationResponse` returns the full custom system prompt, voice IDs, calendar IDs
- **Fix:** Create separate summary/detail response types; omit raw credentials/prompts from summary responses

---

## Test Coverage Gaps

| Layer | Status | Missing |
|---|---|---|
| Domain entities | ✅ Good (~90%) | Service limit (100), FAQ limit (50) edge cases in `TenantServiceTest` |
| Application service | ⚠️ Partial | `findServiceById()`, FAQ/service limit enforcement, timezone validation |
| Repositories | ❌ None | `findByTenantIdAndName`, `findByTenantIdAndActive`, EntityGraph loading |
| Mappers | ❌ None | UUID↔String, null handling |
| Authorization | ❌ None | Cross-tenant access attempt, admin-only endpoints |
| Tenant isolation | ❌ None | Verify tenant A cannot read/modify tenant B data |

**Priority missing tests:**
1. Authorization tests: authenticated user cannot modify another tenant's data
2. `TenantServiceTest`: `findServiceById()`, service/FAQ limit enforcement
3. Repository integration tests with `@DataJpaTest`

---

## Low Priority / Design Observations

- **No audit trail:** No timestamped log of who changed what (compliance gap for multi-tenant SaaS)
- **No soft deletes:** Deleting a tenant is irreversible; consider `deletedAt` flag
- **No domain events:** Configuration changes don't emit events; downstream modules can't react
- **Prompt injection detection is non-blocking:** Warning is logged but request proceeds; document this as intentional
- **No timezone support in BusinessHours:** Hours are local-only; global tenants will need timezone field

---

## Files Reviewed

| File | Lines | Notes |
|---|---|---|
| `domain/TenantConfiguration.java` | 340 | Aggregate root |
| `domain/BusinessHours.java` | 111 | Entity |
| `domain/ServiceDefinition.java` | 113 | Entity |
| `domain/EscalationPolicy.java` | 73 | Value Object |
| `domain/CalendarIntegration.java` | 81 | Value Object |
| `domain/PricingPlan.java` | 26 | Enum |
| `application/TenantService.java` | 190 | Application service |
| `application/TenantContext.java` | 24 | ThreadLocal context |
| `infrastructure/TenantRepository.java` | 32 | JPA repository |
| `infrastructure/ServiceRepository.java` | 52 | JPA repository |
| `api/mapper/TenantMapper.java` | 94 | MapStruct mapper |
| 8x DTO files | — | Request/Response records |
| `config/TenantAutoConfiguration.java` | 18 | Spring config |
| **5 test files** | ~890 | Service + domain tests |

---

## Verification Checklist (after fixes)

1. Run all existing 71 tests - must still pass
2. Add authorization test: call `PUT /api/tenants/{other-id}` with valid API key → expect 403
3. Verify `listTenants()` restricted: non-admin call → expect 403
4. Add `@DataJpaTest` for `ServiceRepository.existsByTenantIdAndName()` to confirm unique constraint
5. Write `TenantServiceTest` cases for 101-service and 51-FAQ limits
6. Confirm no plaintext token in DB after calendar integration update
