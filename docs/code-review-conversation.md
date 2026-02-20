# Code Review: `conversation` Module

## Context

This is a comprehensive code review of the `conversation` module in the Virtual Secretary project. The module implements the AI-powered conversation processing pipeline: receiving voice transcripts, running NLU (Claude), orchestrating conversation state, filling booking slots, and executing domain actions (create booking, check availability, FAQ lookup, human escalation).

The review covers domain models, services, infrastructure (Claude NLU), application service, and actions. Issues are prioritized by severity to guide remediation.

---

## Critical Issues

### 1. Race Condition on `turnSequence` (Conversation.java)
**Files:** `domain/model/Conversation.java` — lines ~59, 196, 246
**Problem:** `turnSequence` is a plain `int` field incremented in both `addUserTurn()` and `addAssistantTurn()` without synchronization. Concurrent API calls for the same conversation will cause duplicate sequence numbers or a `DataIntegrityViolationException` due to a unique constraint on `(conversation_id, sequence_number)`.
**Fix:** Use `@Version` field for optimistic locking, or change `turnSequence` to `AtomicInteger`.

---

### 2. Unsafe Cache Eviction (ConversationApplicationService.java)
**Files:** `application/ConversationApplicationService.java` — lines ~138-143, 508-513
**Problem:** Cache is only evicted when `conversation.getState().isTerminal()`. Conversations that end via timeout or escalation may never trigger eviction, leaving stale objects in Redis. No eviction occurs on state transitions either.
**Fix:** Evict on every `transitionState()` call, or always invalidate after `save()`.

---

### 3. `NumberFormatException` Risk in `ClaudeResponseParser.java`
**Files:** `infrastructure/nlu/claude/ClaudeResponseParser.java` — line ~171
**Problem:** `tryPartialExtraction()` extracts a confidence string via regex and calls `Double.parseDouble()` without any null/format guard. If Claude returns `"confidence": "high"` or similar text, this throws `NumberFormatException` and crashes the fallback parsing path.
**Fix:**
```java
try {
    confidence = Double.parseDouble(confidenceStr);
} catch (NumberFormatException e) {
    confidence = 0.3; // safe default
}
```

---

### 4. Silent Wrong-Duration Fallback in `CreateBookingAction.java`
**Files:** `domain/action/impl/CreateBookingAction.java` — lines ~277-291
**Problem:** `getServiceDuration()` falls back silently to 60 minutes when a service type isn't found. This creates bookings with incorrect duration, breaking calendar availability and potentially causing double-bookings.
**Fix:** Return `ActionResult.failure(...)` when the service type is not found instead of silently using a default.

---

## High Severity Issues

### 5. Lost Domain Events if Event Store Fails (ConversationApplicationService.java)
**Files:** `application/ConversationApplicationService.java` — lines ~504-522
**Problem:** `conversation.clearDomainEvents()` is called after `save()` even when `eventStore.storeAll()` fails. Domain events are permanently lost with no retry opportunity.
**Fix:** Only call `clearDomainEvents()` after event storage succeeds. Consider a transactional outbox pattern for guaranteed delivery.

---

### 6. Reflection Hack in `ClaudeTokenCounter.java`
**Files:** `infrastructure/nlu/claude/ClaudeTokenCounter.java` — lines ~103-115
**Problem:** Uses reflection to call `getGenerationTokens()` — fragile across Spring AI versions, slow, and fails silently. The fallback calculation `totalTokens - promptTokens` is wrong if either value is null.
**Fix:** Use the Spring AI API properly, or pin the Spring AI version and add an assertion check at startup.

---

### 7. No Timezone or Bounds in DateTime Validation (DefaultSlotValidator.java)
**Files:** `domain/service/DefaultSlotValidator.java` — lines ~51-56
**Problem:** Only checks `isAfter(LocalDateTime.now())` — no timezone handling, no minimum notice period (e.g., 15 min), no maximum booking horizon (e.g., 1 year). Users can book in year 2099 or 1 second from now.
**Fix:** Add minimum notice (15 min) and maximum horizon (1 year) constraints; use a clock abstraction for testability.

---

### 8. `subList()` View Returned Without Copy (Conversation.java)
**Files:** `domain/model/Conversation.java` — line ~285
**Problem:** `getRecentTurns()` returns `turns.subList(...)` which is a live view. If `addUserTurn()` is called concurrently while a caller iterates the result, `ConcurrentModificationException` is thrown.
**Fix:** Return `new ArrayList<>(turns.subList(...))` to return a defensive copy.

---

### 9. N+1 Query / Unbounded Load in `getActiveConversations()`
**Files:** `application/ConversationApplicationService.java` — lines ~206-209
**Problem:** `findActiveConversations(tenantId)` loads all conversations for a tenant including all their `Turn` children (OneToMany). No pagination, no fetch limit. Will cause OOM for busy tenants.
**Fix:** Add `Pageable` parameter; use a projection or `@EntityGraph` to control turn loading.

---

### 10. No Idempotency Check in `CreateBookingAction.java`
**Files:** `domain/action/impl/CreateBookingAction.java` — lines ~83-180
**Problem:** If `execute()` is called twice (e.g., retry on network timeout), a duplicate booking is created for the same conversation.
**Fix:** Check for an existing booking by `sourceCallId` / conversation ID before creation.

---

### 11. No Timeout on Action Execution (`ActionExecutor.java`)
**Files:** `domain/action/ActionExecutor.java` — lines ~148-166
**Problem:** Actions call external services (booking API, calendar, knowledge base) with no timeout. A slow external service blocks the calling thread indefinitely, leading to thread pool exhaustion.
**Fix:** Wrap execution in `CompletableFuture.supplyAsync(...).orTimeout(30, SECONDS)`.

---

## Medium Severity Issues

### 12. PII in Logs (ClaudeNaturalLanguageUnderstanding.java)
**Files:** `infrastructure/nlu/claude/ClaudeNaturalLanguageUnderstanding.java` — line ~66-68
**Problem:** Raw transcript is logged at DEBUG level. Transcripts contain names, phone numbers, and email addresses.
**Fix:** Log only a truncated, masked preview (first 50 chars, mask PII patterns).

---

### 13. Hardcoded Confidence Thresholds (DefaultConversationOrchestrator.java)
**Files:** `domain/service/DefaultConversationOrchestrator.java` — lines ~28-29
**Problem:** `0.3` (very low → escalate) and `0.5` (low → clarify) are magic numbers. Not configurable per tenant.
**Fix:** Expose via `ConversationProperties` and inject into the orchestrator.

---

### 14. Incomplete State Machine Documentation (ConversationState.java)
**Files:** `domain/model/ConversationState.java` — line ~10-16
**Problem:** Javadoc has a syntax error (missing closing `>`) and is missing the full transition table (e.g., CONFIRMATION state transitions are absent).
**Fix:** Fix Javadoc and complete the transition table for all 6 states.

---

### 15. English-Only Clarification Prompts (DefaultClarificationStrategy.java)
**Files:** `domain/service/DefaultClarificationStrategy.java`
**Problem:** All clarification prompts are in English, but the rest of the system (Claude error fallbacks) uses Polish. Inconsistent UX.
**Fix:** Translate to Polish or parameterize language from tenant configuration.

---

### 16. `Null` Check Missing in `Turn.toString()` (Turn.java)
**Files:** `domain/model/Turn.java` — line ~208-209
**Problem:** `content.substring(...)` will throw `NullPointerException` if `content` is null.
**Fix:** Guard: `content != null ? content.substring(0, Math.min(50, content.length())) : "(null)"`.

---

## Verification

After applying fixes, verify with:
1. **Existing tests** — all 35 integration tests must remain green: `./gradlew :conversation:test`
2. **Race condition fix** — write a concurrent test that calls `addUserTurn()` from two threads simultaneously and asserts no duplicate sequence numbers
3. **Cache eviction** — add a unit test that calls `transitionState()` and asserts the Redis cache key is removed
4. **Parser robustness** — add a test feeding `"confidence": "very_high"` to `ClaudeResponseParser` and assert it returns a valid `NLUResult` instead of throwing
5. **Booking idempotency** — add a test calling `CreateBookingAction.execute()` twice with the same context and asserting only one booking is created
6. **DateTime validation** — add tests for: booking 10 seconds from now (should fail), booking 5 years from now (should fail), booking 2 days from now (should pass)
