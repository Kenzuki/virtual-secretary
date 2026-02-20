# Code Review: `telephony` Module

## Context

Comprehensive code review of the `telephony` module, which implements the voice processing pipeline: Twilio WebSocket → STT → LLM → TTS → Twilio. The module has grown through multiple stages (8.3 → 10.1 → 10.3) and now contains ~97 source files with 35/35 integration tests passing. This review identifies bugs, security issues, thread-safety gaps, and architectural concerns.

---

## Findings by Severity

### 🔴 HIGH — Bugs and Security Issues

---

**H1. Silent TTS fallback always reports success (`TwilioTTSFallbackService.java`)**

- `speak()` returns `Result.success(null)` without doing anything (3 TODOs inside).
- `isAvailable()` always returns `true`.
- **Impact:** All graceful degradation logic in `VoiceProcessingOrchestrator` that relies on the fallback (lines 477–489, 750–752, 878–880) silently does nothing. The caller believes the fallback worked. Critical path is broken in production.
- **Fix:** Either implement Twilio TTS via a `<Say>` TwiML redirect, or change `isAvailable()` to return `false` until implemented. The current state gives false confidence to the error handling logic.

---

**H2. Insecure Jackson type validator in `CacheConfiguration.java:41`**

```java
.enableDefaultTyping(BasicPolymorphicTypeValidator.builder()
    .allowIfBaseType(Object.class)  // ← allows ANY class
    .build())
```

- Allowing any class as a base type defeats the security purpose of `BasicPolymorphicTypeValidator`. If Redis is compromised or accessible by an attacker, arbitrary Java classes could be instantiated during deserialization (deserialization gadget attack).
- **Fix:** Restrict to specific base types: `allowIfBaseType(Call.class)`, `allowIfBaseType(MediaStreamSession.class)`, etc. Or use `allowIfSubType` for the specific domain package.

---

**H3. Hardcoded (non-configurable) auto-escalation message (`VoiceProcessingOrchestrator.java:675`)**

```java
String escalationMessage = "Przepraszam, mam problemy techniczne. Łączę Cię z naszym konsultantem.";
```

- `handleAutoEscalation()` uses a hardcoded Polish string instead of `properties.getCriticalDegradationMessage()` which exists for exactly this purpose.
- `handleCriticalDegradation()` correctly uses the configurable property; `handleAutoEscalation()` does not.
- **Impact:** Message is not overridable by configuration, not tenant-aware, inconsistent with the rest of the codebase.
- **Fix:** Replace with `properties.getCriticalDegradationMessage()`.

---

**H4. Hardcoded confidence score corrupts analytics (`SpeechProcessingService.java:140`)**

```java
double averageConfidence = 0.85; // TODO: Calculate from accumulated segments
```

- This hardcoded value is embedded in `TranscriptFinalized` events and written to `MediaStreamSession`.
- **Impact:** Any consumer of `TranscriptFinalized` (including confidence-based routing logic) receives a fake value. The `minConfidenceThreshold` check in `VoiceProcessingOrchestrator` uses the value from the STT segment directly (correct), but end-of-call analytics are permanently wrong.
- **Fix:** Track confidence values from each `TranscriptSegment` during `handleTranscriptSegment()` and compute the real average on `finalizeForSession()`.

---

**H5. Cache invalidation mismatch in `CallRepository` / `CallService`**

- `findByTwilioCallSid` is cached with key `#twilioCallSid`.
- `findByIdAndTenantId` is cached with key `#id + '-' + #tenantId`.
- `@CacheEvict` in `CallService` evicts `calls` cache by `twilioCallSid.value()`. When a call is updated via `findByTwilioCallSid` path (e.g. `attachRecording`, `answerCall`), the `id-tenantId` key is **never evicted**.
- **Impact:** Subsequent calls to `findByIdAndTenantId` for the same call return stale cached data (outdated status, missing recording URL) for up to 10 minutes.
- **Fix:** Add `@CacheEvict(value = "calls", key = "#id + '-' + #tenantId")` to all `CallService` mutation methods, or use `allEntries = true` for the `calls` cache.

---

### 🟡 MEDIUM — Design Issues and Thread Safety

---

**M1. `ErrorTracker` is not thread-safe (`VoiceProcessingOrchestrator.java:86–94`)**

```java
private static class ErrorTracker {
    int consecutiveSTTErrors = 0;  // plain int, no synchronization
    boolean hasEscalated = false;  // plain boolean
    ...
}
```

- `processTranscript()` runs on HTTP/async threads; `checkSilenceTimeouts()` runs on the Spring scheduler thread.
- Both access the same `ErrorTracker` instance (via `errorTrackers.get(streamSid)`) without synchronization.
- **Fix:** Declare fields as `volatile`, use `AtomicInteger`/`AtomicBoolean`, or add `synchronized` blocks. At minimum, `hasEscalated` and `hasOfferedEscalation` should be `volatile boolean`.

---

**M2. Circular dependency resolved via `@Lazy` (`VoiceProcessingOrchestrator.java:197`)**

```java
@Lazy MediaStreamService mediaStreamService
```

- `VoiceProcessingOrchestrator` → `MediaStreamService` → `VoiceProcessingOrchestrator` circular dependency. The `@Lazy` workaround defers creation but the circular design remains.
- **Fix:** Extract an interface or event-based callback (e.g., `StreamTerminationPort`) so that `VoiceProcessingOrchestrator` signals termination without knowing about `MediaStreamService`. This also improves testability.

---

**M3. `@Transactional` on high-frequency `handleMedia()` (`MediaStreamService.java:201`)**

- `handleMedia()` is called for every incoming audio chunk at ~50 chunks/second (20ms interval per Twilio docs).
- Starting a JPA transaction + session for each chunk creates severe overhead (connection pool contention, session-scoped dirty checking on `session.recordReceivedChunk()`).
- The session is also persisted on every chunk (`sessionRepository.save(session)`), compounding the issue.
- **Fix:** Remove `@Transactional` from `handleMedia()`. Track chunk count in memory (already in `activeSessions` map). Persist the session in batch (e.g., every 100 chunks, already partially done with `% 100` check in `recordSentChunk()`).

---

**M4. `ElevenLabsCircuitBreaker` allows all traffic in HALF_OPEN (`ElevenLabsCircuitBreaker.java:110–111`)**

```java
// HALF_OPEN: allow one request to test recovery
return true;  // ← allows ALL requests, not just one
```

- Standard circuit breaker pattern allows only **one** probe request in HALF_OPEN; other requests should be rejected or queued. Here all requests pass through, which defeats the protection during recovery.
- **Fix:** Add an `AtomicBoolean probeInFlight` flag; only set it true and allow one request when entering HALF_OPEN; reject others until `recordSuccess()` closes the circuit.

---

**M5. Inconsistent escalation threshold between `shouldEscalate()` and `updateDegradationLevel()`**

- `shouldEscalate(threshold)` uses `> threshold` (strict, line 142).
- `updateDegradationLevel()` uses `>= 3` (inclusive, line 159).
- With `maxConsecutiveErrors=3`: `shouldEscalate(3)` requires **4 errors** to return true; the degradation system escalates at **3 errors**.
- **Impact:** The legacy path at lines 395–399 is dead code — the degradation system always intercepts first. But if degradation is disabled, the legacy path requires one extra error. The code comment at line 393 acknowledges this but calls it "legacy" without removing it.
- **Fix:** Remove the dead legacy auto-escalation check (lines 392–400) and rely solely on the degradation system. Or fix `shouldEscalate` to use `>=`.

---

**M6. Recording URL returned without signing (`CallService.java:514`)**

```java
// TODO: Generate signed URL with expiration for security
return Result.success(call.getRecordingUrl());
```

- Raw Twilio recording URLs are long-lived and accessible to anyone with the URL.
- **Fix:** Generate time-limited signed URLs (Twilio supports signed recordings) before returning to the API consumer.

---

### 🟢 LOW — Code Quality

---

**L1. `VoicePipelineProperties` uses old-style mutable JavaBean instead of `record`**

- All other properties classes (`TwilioProperties`, `ElevenLabsProperties`, `DeepgramProperties`) are immutable Java records.
- `VoicePipelineProperties` is a mutable class with 336 lines of getters/setters (boilerplate).
- **Fix:** Convert to an `@ConfigurationProperties` `record` for consistency and immutability. Requires replacing setter-based binding with canonical constructor.

---

**L2. `handleProcessingError()` creates a misleading `ESCALATE` action response (`VoiceProcessingOrchestrator.java:636–647`)**

```java
ConversationResponse response = ConversationResponse.of(
    conversationId, errorMessage, ESCALATE, ESCALATION, ...
);
return Result.success(response);
```

- The response has `action=ESCALATE` but this is returned directly to the WebSocket handler without triggering the `handleEscalation()` code path. The escalation is never executed; only the error message is spoken.
- **Impact:** The response object is semantically wrong (says ESCALATE but no escalation happens), which could confuse consumers of `processTranscript()` result.
- **Fix:** Use `PROVIDE_INFORMATION` or `REQUEST_CLARIFICATION` as the action, and change state to something that reflects error recovery.

---

**L3. `checkSilenceTimeouts()` modifies map while iterating (`VoiceProcessingOrchestrator.java:1082–1083`)**

```java
for (Map.Entry<String, Instant> entry : lastUserUtteranceTime.entrySet()) {
    ...
    lastUserUtteranceTime.remove(streamSid);  // ← remove during iteration
```

- While `ConcurrentHashMap` iteration is safe (won't throw `ConcurrentModificationException`), the remove-during-iteration may cause the same entry to still be processed after removal in edge cases. The current behavior is functionally safe but worth documenting explicitly.
- **Fix:** Collect streams to remove in a list, then remove after the loop.

---

**L4. `getTenantIdForStream()` performs two DB queries in the scheduled task (`VoiceProcessingOrchestrator.java:1111–1118`)**

- Called once per active stream every 10 seconds: `findByStreamSid()` + `findById()`.
- With 100 concurrent calls, this is 200 DB queries every 10 seconds from the silence detector alone.
- **Fix:** Store `tenantId` alongside `conversationId` in `streamToConversationMap` (use a simple value object or a second map `streamToTenantIdMap`), eliminating DB queries in the hot scheduled path.

---

**L5. `CacheConfiguration` comment indicates known workaround is still in place**

```java
// NOTE: Removed disableCachingNullValues() to allow caching empty Optionals
// This is a temporary workaround for Jackson/SpEL incompatibility
```

- The workaround (caching `null` / empty `Optional`s) was introduced in February 2026 as "temporary." This means Redis can store and serve `null` values which wastes memory and can mask data-not-found scenarios.
- The proper fix (null-safe SpEL `unless`) is already applied on statistics methods but not on `findByTwilioCallSid` and `findByIdAndTenantId`.
- **Fix:** Add `unless = "#result == null || !#result.isPresent()"` to the two Optional-returning methods and re-enable `disableCachingNullValues()`.

---

## Summary Table

| ID | Severity | File | Short Description |
|----|----------|------|-------------------|
| H1 | 🔴 HIGH | `TwilioTTSFallbackService.java` | Fallback silently does nothing, always reports success |
| H2 | 🔴 HIGH | `CacheConfiguration.java:41` | Overly permissive Jackson type allows deserialization gadgets |
| H3 | 🔴 HIGH | `VoiceProcessingOrchestrator.java:675` | Hardcoded (non-configurable) escalation message |
| H4 | 🔴 HIGH | `SpeechProcessingService.java:140` | Hardcoded `0.85` confidence corrupts analytics |
| H5 | 🔴 HIGH | `CallRepository.java` + `CallService.java` | Stale cache from `findByIdAndTenantId` never evicted |
| M1 | 🟡 MED | `VoiceProcessingOrchestrator.java:86–94` | `ErrorTracker` fields not thread-safe |
| M2 | 🟡 MED | `VoiceProcessingOrchestrator.java:197` | Circular dependency via `@Lazy` |
| M3 | 🟡 MED | `MediaStreamService.java:201` | `@Transactional` on 50Hz audio chunk handler |
| M4 | 🟡 MED | `ElevenLabsCircuitBreaker.java:110` | HALF_OPEN allows all requests instead of one probe |
| M5 | 🟡 MED | `VoiceProcessingOrchestrator.java:142,395` | Inconsistent threshold (`>3` vs `>=3`), dead code |
| M6 | 🟡 MED | `CallService.java:514` | Recording URL returned without signing |
| L1 | 🟢 LOW | `VoicePipelineProperties.java` | Mutable class inconsistent with other record-based properties |
| L2 | 🟢 LOW | `VoiceProcessingOrchestrator.java:636` | `handleProcessingError` returns misleading ESCALATE action |
| L3 | 🟢 LOW | `VoiceProcessingOrchestrator.java:1082` | Map modification during iteration (safe but fragile) |
| L4 | 🟢 LOW | `VoiceProcessingOrchestrator.java:1111` | 2 DB queries per active stream per 10s in scheduled task |
| L5 | 🟢 LOW | `CacheConfiguration.java:46` | Long-standing "temporary" null caching workaround |

---

## Verification

The review is read-only / analytical — no code changes required for the review document itself.

To verify the findings:
1. **H1**: Check that TTS fallback never speaks (add log assertion test).
2. **H2**: Run a Redis vulnerability scanner or review Jackson CVEs for `allowIfBaseType(Object.class)`.
3. **H3**: Search for literal `"Przepraszam, mam problemy techniczne"` in source — it appears only in `handleAutoEscalation`, not in properties.
4. **H4**: Run `testHappyPathCompleteCallFlow` and assert `averageConfidence != 0.85` in the finalized event — currently impossible since it's always 0.85.
5. **H5**: Write a test that updates a call via twilioCallSid, then reads it via id+tenantId — it will return stale pre-update state.
6. **M1**: Add `Thread.sleep(10)` between error recording and `checkSilenceTimeouts()` under load; observe incorrect counter values.
7. **M3**: Profile under load — measure transaction overhead per audio chunk.
