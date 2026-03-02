# Code Review: `telephony` Module

## Overview

The telephony module orchestrates voice call processing — Twilio WebSocket streams, STT (Whisper/Deepgram/AgentCli), LLM (Claude via conversation module), TTS (ElevenLabs/Piper), escalation, and metrics. It's well-structured with clear DDD layers and good separation of concerns.

**Verdict:** Solid architecture with some important concurrency bugs, a god-class that needs splitting, and gaps in test coverage.

---

## CRITICAL — Concurrency Bugs

### 1. WebSocket client callback/session map leaks
**Files:** `infrastructure/deepgram/DeepgramWebSocketClient.java`, `infrastructure/elevenlabs/ElevenLabsWebSocketClient.java`

Both clients maintain 3 parallel `ConcurrentHashMap`s (`sessions`, `callbacks`, `sequenceCounters`). The `afterConnectionClosed()` handler only removes from `sessions` — it does **not** clean `callbacks` or `sequenceCounters`. If a WebSocket connection drops without an explicit `disconnect()` call, those maps leak indefinitely.

**Fix:** Move all 3 removals into `afterConnectionClosed()` (or a shared `cleanupSession(streamSid)` method), and make `disconnect()` delegate to it.

### 2. TwilioMarkTracker — TOCTOU race in `awaitMark()`
**File:** `application/TwilioMarkTracker.java:34-46`

```java
CompletableFuture<Void> future = pendingMarks.get(markName);   // read
if (future == null) return false;
future.get(timeoutMs, ...);                                     // blocks
pendingMarks.remove(markName);                                  // remove on timeout
```

Between the `get()` timeout and the `remove()`, `resolveMark()` on another thread could have already removed and completed the future. The `remove()` in the catch block is a no-op in that case (harmless), but if `resolveMark()` runs *after* the `get()` but *before* the `remove()`, the successfully resolved mark is still removed — future `awaitMark` callers for that mark get `null`. In practice this is low-risk because marks are one-shot, but the correct pattern is:

```java
CompletableFuture<Void> future = pendingMarks.remove(markName); // atomic remove
if (future == null) return false;
try { future.get(timeoutMs, ...); return true; }
catch (...) { return false; }
```

### 3. `cleanupForStream()` prefix collision
**File:** `application/TwilioMarkTracker.java:50`

```java
pendingMarks.keySet().removeIf(k -> k.startsWith(streamSid));
```

If stream SIDs share a common prefix (e.g. `MZ1234` vs `MZ12345`), cleanup for the shorter one kills marks for the longer one. Use a delimiter: `k.startsWith(streamSid + "_")`.

### 4. VoiceProcessingOrchestrator — multi-map consistency
**File:** `application/VoiceProcessingOrchestrator.java:67-85`

Six independent `ConcurrentHashMap`s are updated non-atomically during `finalizePipeline()`. The `@Scheduled checkSilenceTimeouts()` reads `lastUserUtteranceTime` and then `streamToConversationMap` — between those two reads, `finalizePipeline()` on another thread can remove the stream from both maps, causing a `null` conversationId. The code guards with `if (conversationId != null)`, but this is fragile.

**Fix:** Bundle per-stream state into a single `StreamContext` record stored in one `ConcurrentHashMap<String, StreamContext>`. Removal is then atomic.

---

## HIGH — Design & Architecture

### 5. VoiceProcessingOrchestrator is a god class (~1600 lines)
This single class handles: pipeline orchestration, greeting, goodbye, silence detection, conversation timeout, error tracking, degradation levels, auto-escalation, metrics aggregation, and mark management. The inner `ErrorTracker` class alone is ~120 lines.

**Recommendation:** Extract into focused services:
- `TimeoutHandler` — silence detection + conversation timeout (`@Scheduled` methods)
- `DegradationManager` — error tracking, degradation level computation, escalation triggers
- `VoiceProcessingMetricsAggregator` — metrics collection + summary
- Keep the orchestrator as a thin coordinator that delegates

### 6. Residual circular dependency
`MediaStreamService` injects `VoiceProcessingOrchestrator` directly (line 46), while `VoiceProcessingOrchestrator` communicates back via `ApplicationEventPublisher`. The M2 fix broke the cycle but left a one-way direct reference. If `MediaStreamService` ever needs to be injected into `VoiceProcessingOrchestrator` again, the cycle returns.

**Recommendation:** Make the communication fully event-driven in both directions, or introduce an interface.

### 7. Hard-coded magic numbers
| Value | Location | Should be |
|-------|----------|-----------|
| Recording token TTL (3600000ms) | `RecordingTokenService` | `TwilioProperties` field |
| Audio buffer capacity (1000) | `AudioBufferManager:23` | `VoicePipelineProperties` |
| Stale session timeout (5min) | `MediaStreamService:39` | `VoicePipelineProperties` |
| Metrics export interval (5s) | `MetricsExporter:79` | Property |
| Batch persistence threshold (100 chunks) | `MediaStreamSession` | Property |

---

## MEDIUM — Correctness & Robustness

### 8. `MetricsExporter.AtomicDouble` is not atomic
**File:** `application/MetricsExporter.java:101-115`

The inner `AtomicDouble` is just `volatile double` with get/set. While `volatile` ensures visibility, Prometheus gauge reads are not coordinated with the multi-step `updateMetrics()` — a scrape mid-update sees a mix of old and new values. Use `java.util.concurrent.atomic.DoubleAdder` or Guava's `AtomicDouble`, or just use `AtomicLong` storing `Double.doubleToLongBits()`.

### 9. `AudioBufferManager.hasSpeakingAudio()` — benign race
**File:** `application/AudioBufferManager.java:111-114`

The check-then-act pattern (check `hasSpeakingAudio()`, then buffer incoming) has a window where TTS audio drains between the check and the buffering. This means some user audio may be incorrectly suppressed or passed through. For voice calls this is a minor glitch, not a data loss issue, but worth noting.

### 10. `SilenceDetectingAudioBuffer.flushAndNotify()` — exception swallows audio
**File:** `infrastructure/whisper/SilenceDetectingAudioBuffer.java`

Buffer is `reset()` before the callback executes. If the callback throws, that audio data is permanently lost. Move `reset()` after the callback, or wrap in try-catch with logging.

### 11. `MediaStreamService.cleanupStaleSessions()` — nested transactions
The `@Scheduled @Transactional` method calls `handleError()` which is also `@Transactional`. Spring's default proxy-based transactions don't intercept self-invocations on the same bean, so the inner `@Transactional` is effectively ignored. If `handleError()` is also called externally where its `@Transactional` matters, this asymmetry could cause subtle bugs.

### 12. No `@Transactional` on `checkSilenceTimeouts()`
The `@Scheduled` method in `VoiceProcessingOrchestrator` accesses repositories but has no transaction, risking `LazyInitializationException` if entities have lazy associations.

---

## LOW — Code Quality & Maintainability

### 13. `ErrorTracker` inner class should be extracted
Move to its own file (`application/ErrorTracker.java`). Makes it independently testable and reduces orchestrator file size.

### 14. WebSocket handler cleanup duplication
**File:** `TwilioMediaStreamHandler` — `afterConnectionClosed()` and `handleTransportError()` contain identical cleanup logic. Extract a `cleanupSession(streamSid)` method.

### 15. Inconsistent error handling style
Some methods return `Result<T>` (good functional style), others throw exceptions, others log and return void. The domain layer consistently uses `Result<T>`, but the application layer mixes approaches. Standardize on `Result<T>` for all cross-boundary calls.

### 16. Inconsistent test naming convention
Mix of `test*` prefix (integration tests) and `should*` BDD style (unit tests). Pick one and standardize.

### 17. Missing `toString()` masking for `CallerId` in all log sites
`LogMasker.maskPhoneNumber()` is used in some places, but `callerId.masked()` is available and not always used. `TwilioSignatureValidator` logs full URLs without masking sensitive params.

---

## Test Coverage Gaps

### Untested critical components (HIGH priority)
| Component | Risk | Why it matters |
|-----------|------|----------------|
| `MediaStreamService` | HIGH | Core WebSocket lifecycle, stale session cleanup, audio coordination |
| `ElevenLabsTextToSpeechService` | HIGH | WebSocket TTS streaming, circuit breaker, cache, fallback |
| `DeepgramSpeechToTextService` | HIGH | WebSocket STT streaming |
| `SpeechSynthesisService` | HIGH | Provider fallback logic |

### Untested components (MEDIUM priority)
| Component | Risk |
|-----------|------|
| `MetricsExporter` | Prometheus gauge registration |
| `CallController` endpoints | REST API layer, recording download |
| `VoicePipelineEventListener` | Event orchestration |
| Cross-tenant isolation | No test for tenant A accessing tenant B's call |

### Test quality observations
- Integration tests (35/35 passing) cover happy path, errors, degradation, escalation, timeouts well
- `lenient()` mocking in `VoiceProcessingOrchestratorTest` hides unused stub warnings — review which mocks are actually needed
- Repository tests don't exist for custom `@Query` methods

---

## Summary of Recommended Actions

**Immediate (bugs):**
1. Fix WebSocket client callback/session map leaks in Deepgram + ElevenLabs clients
2. Fix `TwilioMarkTracker.cleanupForStream()` prefix collision (add delimiter)
3. Fix `SilenceDetectingAudioBuffer.flushAndNotify()` exception handling

**Short-term (design):**
4. Bundle per-stream state into a single `StreamContext` to eliminate multi-map races
5. Extract `ErrorTracker`, timeout handling, and degradation logic from the orchestrator
6. Replace `MetricsExporter.AtomicDouble` with a proper atomic type
7. Externalize hard-coded values to properties

**Medium-term (coverage):**
8. Add unit tests for `MediaStreamService`, `ElevenLabsTextToSpeechService`, `DeepgramSpeechToTextService`
9. Add REST API tests for `CallController`
10. Add cross-tenant isolation tests
