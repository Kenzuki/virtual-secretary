# Code Review: `conversation` Module

## Overview

Well-architected DDD module (~69 source files) with clear layering: domain model, application services, infrastructure (Claude NLU, Redis cache, JPA persistence), and action system. Strategy pattern used consistently for extensibility. Overall code quality is high — the findings below are refinements, not fundamental issues.

---

## HIGH Severity

### H1. Deprecated `CallerId.phoneNumber()` usage in `Conversation` constructor
**File:** `Conversation.java:68`
```java
this.callerId = callerId.phoneNumber(); // @Deprecated(forRemoval = true)
```
The same deprecated call appears at `Conversation.java:92` in `registerEvent(...)`. Should use `callerId.identifier()` in both places.

### H2. `synchronized` on JPA entity methods — wrong layer for concurrency control
**File:** `Conversation.java:180, 235, 281`

`addUserTurn()`, `addAssistantTurn()`, and `getRecentTurns()` are `synchronized`, but:
- JPA entities are not shared across threads — each transaction gets its own managed instance
- `@Version` optimistic locking already handles concurrent writes
- `getTurns()` (line 328) returns `Collections.unmodifiableList(turns)` but *without* synchronization, creating an inconsistency
- `synchronized` on entity methods can cause subtle issues with JPA proxies

**Recommendation:** Remove `synchronized` keywords. The existing `@Version` field + `@Transactional` isolation is the correct concurrency mechanism.

### H3. `ObjectMapper` bean conflicts with other modules
**File:** `RedisConfiguration.java:41-48`

Declares a plain `@Bean ObjectMapper` (no qualifier, no `@Primary`) that will compete with any other `ObjectMapper` bean in the application context. This can silently change serialization behavior for the entire app.

**Recommendation:** Either add `@Qualifier("conversationObjectMapper")` or remove the bean and inject the existing application-wide `ObjectMapper` with `JavaTimeModule` registered centrally.

---

## MEDIUM Severity

### M1. Duplicated "load conversation" boilerplate (DRY violation)
**File:** `ConversationApplicationService.java:120-126, 247-252, 297-302, 346-351, 369-374, 407-413`

The same cache-first-then-repository pattern is copy-pasted **6 times**:
```java
Optional<Conversation> cached = cache.get(tenantId, conversationId);
Conversation conversation = cached.orElseGet(() -> {
    return repository.findByIdAndTenantId(conversationId, tenantId)
            .orElseThrow(() -> new IllegalArgumentException(...));
});
```
**Recommendation:** Extract a `private Conversation loadConversation(UUID tenantId, UUID conversationId)` helper.

### M2. Duplicated "store and publish events" boilerplate
**File:** `ConversationApplicationService.java:95-101, 144-150, 271-277, 321-327, 513-519`

Same event-store + outbox + clear pattern repeated **5 times**.
**Recommendation:** Extract a `private void publishDomainEvents(Conversation conversation)` helper.

### M3. Broad `catch (Exception e)` in `LookupFAQAction.performSemanticSearch()`
**File:** `LookupFAQAction.java:229-231`

Catches all exceptions including unchecked programming errors and returns an empty list. This silently swallows bugs.
**Recommendation:** Catch specific expected exceptions (e.g., `HttpClientErrorException`, `TimeoutException`) and let unexpected ones propagate.

### M4. Broad `catch (Exception e)` in `CreateBookingAction.execute()`
**File:** `CreateBookingAction.java:217-220`

Catches all exceptions and formats `e.getMessage()` into user-facing text. This could leak internal details (stack trace fragments, class names).
**Recommendation:** Catch specific exceptions and use a generic user-facing message for unexpected failures.

### M5. Idempotency guard has duplicated filter logic
**File:** `CreateBookingAction.java:125-133`

The `anyMatch` predicate on lines 125-128 is copy-pasted for `filter` on lines 130-132. If one changes without the other, the idempotency check breaks.
```java
if (existing.stream().anyMatch(a -> ...SCHEDULED || ...CONFIRMED || ...RESCHEDULED)) {
    Appointment existingAppt = existing.stream()
        .filter(a -> ...SCHEDULED || ...CONFIRMED || ...RESCHEDULED)  // same predicate
        .findFirst().orElseThrow();
```
**Recommendation:** Extract to a `Predicate<Appointment>` or use a single stream with `findFirst()` + `ifPresent()`.

### M6. `ActionOrchestrationService.mapConversationActionToActionName()` returns `null` for unmapped actions
**File:** `ActionOrchestrationService.java:158-165`

The `default -> null` case means adding a new `ConversationAction` enum value that passes `requiresActionExecution()` but has no name mapping will fail silently. The caller (line 99) handles it, but this is fragile.
**Recommendation:** Throw `IllegalStateException` in the default case since the switch only covers values that passed `requiresActionExecution()`.

### M7. `LocalDateTime.now()` called directly in domain model
**File:** `Conversation.java:70-71, 118, 123, 215, 251`

Multiple calls to `LocalDateTime.now()` without an injected `Clock`, making time-dependent behavior untestable and non-deterministic (e.g., `createdAt` and `updatedAt` could differ by nanoseconds in the constructor).
**Recommendation:** Accept a `Clock` parameter in the factory method or use a test-friendly clock utility.

### M8. `ZoneId.systemDefault()` dependency in actions
**Files:** `CheckAvailabilityAction.java`, `DefaultSlotValidator.java`

Time operations rely on JVM default timezone. In a containerized deployment, this depends on the Docker image's timezone setting.
**Recommendation:** Make timezone configurable via tenant configuration or application properties.

---

## LOW Severity

### L1. Comment says "Step 2" twice in `DefaultConversationOrchestrator`
**File:** `DefaultConversationOrchestrator.java:67, 93`

Lines 67 and 93 both have `// Step 2:` comments. The second should be `// Step 3:` (and subsequent steps renumbered).

### L2. Hardcoded Polish strings spread across service layer
**Files:** `DefaultConversationOrchestrator.java:63, 70, 98, 104, 113, 123, 168, 180, 195`; `LookupFAQAction.java:79, 123, 147`; `ConversationApplicationService.java:470, 479`

Hardcoded Polish UI text in domain/application code makes i18n impossible and mixes presentation with business logic.
**Recommendation:** Extract to message resource files or a response builder service.

### L3. `getContext(3)` magic number
**File:** `ConversationApplicationService.java:353, 418`; `DefaultConversationOrchestrator.java:81, 205`

The number `3` (recent turns count) appears multiple times with no constant or configuration property.
**Recommendation:** Extract to `ConversationProperties` or define as a named constant.

### L4. `enhanceResponseWithActionResult()` mixes English and Polish
**File:** `ConversationApplicationService.java:572-588`

`"Your booking has been confirmed"` (English) vs Polish strings elsewhere. Inconsistent user-facing language.

### L5. Silent `DateTimeParseException` handling in `ConversationSlot.parseDateTime()`
Date parsing failures return `Optional.empty()` with no logging, making slot extraction issues hard to diagnose.

### L6. Model name hardcoded
**File:** `ClaudeNaturalLanguageUnderstanding.java:35`
```java
private static final String MODEL_NAME = "claude-3-5-sonnet-20241022";
```
Should come from `ContextManagementProperties` or Spring AI configuration.

---

## Positive Observations

- **Strong value object discipline**: `CallerId`, `Confidence`, `Intent`, `ConversationSlot`, `ConversationId` — proper validation, immutability
- **Clean state machine**: `ConversationState.canTransitionTo()` prevents invalid transitions
- **Strategy pattern**: Every major concern (NLU, slot filling, validation, clarification, actions) is behind an interface
- **Optimistic locking**: `@Version` on aggregate root
- **PII masking**: `LogMasker` used consistently in log statements
- **Cache-eviction-on-write**: `updateCacheAfterSave()` correctly evicts rather than puts (avoids stale version issues — well documented in the comment)
- **Idempotent booking**: Conversation-sourced deduplication prevents duplicate appointments
- **Token management**: Context truncation with safety margins prevents API errors
- **Fallback NLU result**: Graceful degradation on Claude API failure

---

## Summary

| Severity | Count | Key Areas |
|----------|-------|-----------|
| HIGH     | 3     | Deprecated API usage, misplaced synchronization, bean conflict |
| MEDIUM   | 8     | DRY violations, broad exception handling, null-returning switch, clock injection |
| LOW      | 6     | Magic numbers, hardcoded strings, inconsistent language, comment typo |

**Most impactful quick wins:**
1. Remove `synchronized` from `Conversation` (H2) — simplifies code, eliminates false sense of safety
2. Extract `loadConversation()` and `publishDomainEvents()` helpers (M1, M2) — reduces ~60 lines of duplication
3. Replace `callerId.phoneNumber()` with `callerId.identifier()` (H1) — resolves deprecation before removal
