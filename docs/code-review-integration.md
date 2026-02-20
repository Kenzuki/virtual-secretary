# Code Review: `integration` Module

## Context

This is a code review of the `integration` module, which handles Google Calendar OAuth 2.0 authorization, token lifecycle management, and calendar CRUD + availability operations. The module follows a layered DDD structure: API → Application → Domain → Infrastructure.

---

## Summary

The module is well-architected with good separation of concerns, rich domain models, proper use of `Result<T>` for error handling, and solid security foundations (AES-256-GCM at rest, HMAC-signed OAuth state). However, several **critical bugs** and **medium-severity issues** need attention before production use.

---

## Critical Bugs

### 1. Token Refresh Request Missing Credentials
**File:** `integration/src/main/java/.../application/OAuthTokenService.java:142-146`

`performTokenRefresh()` sends only `grant_type` and `refresh_token` to Google. Google requires `client_id` and `client_secret` in the refresh request. This means **all token refreshes silently fail** (Google returns 401).

```java
// Current — missing client_id and client_secret
body.add("grant_type", "refresh_token");
body.add("refresh_token", refreshToken);

// Required by Google OAuth spec
body.add("client_id", properties.clientId());
body.add("client_secret", properties.clientSecret());
```

Note: `OAuthTokenService` does not currently have a reference to `GoogleOAuthProperties` — this dependency would need to be injected.

---

### 2. Refresh Token Overwritten with Null
**File:** `OAuthTokenService.java:162-166`

Google does not always return a new `refresh_token` in the token refresh response (it only does so when the previous one is invalidated). The code blindly stores whatever Google returns, potentially overwriting a valid refresh token with `null`.

```java
// Vulnerable: refresh_token may be null from Google
return new RefreshTokenResponse(
    (String) responseBody.get("access_token"),
    (String) responseBody.get("refresh_token"),  // null if Google omits it
    ...
);

// Then:
token.updateTokens(response.accessToken(), response.refreshToken(), ...);  // null passed
```

Fix: only call `updateTokens` with the existing token's refresh token when the response omits one.

---

### 3. Scope Not Updated on Re-Authorization
**File:** `OAuthTokenService.java:60-63`

When a tenant re-authorizes (token already exists), `scope` is not updated in `updateTokens()`. If the user expanded or reduced permissions, the stored scope stays stale.

```java
token.updateTokens(accessToken, refreshToken, expiresAt);  // scope not passed
```

---

## Medium Issues

### 4. No HTTP Timeouts on RestTemplate
**Files:** `OAuthTokenService.java:37`, `GoogleOAuthService.java:47`

Both services create `new RestTemplate()` with no timeout configured. HTTP calls to `oauth2.googleapis.com` have no connect/read timeout, so a network hang will block a thread indefinitely (→ thread pool exhaustion in production).

```java
this.restTemplate = new RestTemplate();  // no timeouts
```

Fix: inject a shared, timeout-configured `RestTemplate` bean (e.g., from `SpeechProcessingConfiguration`), or configure `SimpleClientHttpRequestFactory` with connect/read timeouts.

---

### 5. Google Calendar Client Created Per Request (No Connection Reuse)
**File:** `GoogleCalendarService.java:311-318` (`createCalendarService()`)

A new `NetHttpTransport` and `Calendar` service instance is created on every API call. This prevents HTTP connection reuse and adds overhead per request. The Calendar service is stateless and could be cached per-tenant or per-token with invalidation on refresh.

---

### 6. Fragile 404 Detection via String Matching
**Files:** `GoogleCalendarService.java:180`, `:215`, `:252`

Google API exceptions are `GoogleJsonResponseException` (a subtype of `IOException`) with a structured `getStatusCode()`. The current approach matches against the raw message string, which is brittle:

```java
if (e.getMessage() != null && e.getMessage().contains("404")) {
```

Fix: cast to `GoogleJsonResponseException` and check `e.getStatusCode() == 404`.

---

### 7. Provider Identification via Class Name (CGLIB Fragility)
**File:** `CalendarApplicationService.java:217-231`

```java
String className = integration.getClass().getSimpleName();
if (className.contains("Google")) { ... }
```

Spring may wrap beans with CGLIB proxies (e.g., when `@Transactional` is added). CGLIB proxy class names are `GoogleCalendarService$$SpringCGLIB$$0`, which still contains "Google" — safe for now, but fragile. A cleaner approach is to add a `CalendarProvider providerType()` method to the `CalendarIntegration` interface.

---

### 8. No Pagination in `listEvents()`
**File:** `GoogleCalendarService.java:281-295`

Only the first page of results is retrieved (max `maxResultsPerPage`, default 250). If a tenant has more events, they are silently truncated. Google's API returns a `nextPageToken` in the response that should be followed.

---

### 9. `revokeAccess()` Does Not Revoke on Google's Side
**File:** `OAuthTokenService.java:173-182`

Deleting the token from the local DB does not revoke it from Google. The token remains valid on Google's authorization server until it expires (typically 1 hour). The proper approach is to also call `https://oauth2.googleapis.com/revoke?token=<access_token>` before deleting.

---

### 10. `hasActiveConnection()` Checks Existence, Not Validity
**File:** `CalendarApplicationService.java:191` → `OAuthTokenService.java:187-189`

`hasActiveConnection()` returns `true` if a row exists in the DB, regardless of whether the token is expired and its refresh token is invalid. After fix #1 (token refresh), this may still mislead callers into thinking the connection is healthy.

---

## Low / Style Issues

### 11. Unchecked Cast on Google Token Response
**Files:** `GoogleOAuthService.java:148-156`, `OAuthTokenService.java:159-166`

`Map.class` is used for `RestTemplate.exchange`, then values are cast unsafely. If Google changes a field type, `ClassCastException` is thrown at runtime with no meaningful error message. Use a proper DTO record or Jackson's `ObjectMapper.convertValue()`.

---

### 12. `AvailabilityChecker.generateSlotsForDay()` — Redundant Break
**File:** `AvailabilityChecker.java:153-155`

The `if (slotEnd.isAfter(dayEnd)) break;` check is partially redundant given the `slotEnd.isAfter(closeInstant)` check on line 148 — but needed because `dayEnd` can equal `queryEnd` when the query ends before business close. The logic is correct but could be clarified with a comment.

---

### 13. `testToken()` — Public `refreshAccessToken()` Exposure
**File:** `OAuthTokenService.java:102`

`refreshAccessToken(OAuthToken token)` is `public` — it accepts a domain entity directly. This leaks domain internals to callers and makes the method directly testable in ways that bypass `getValidAccessToken()`. Consider making it `private` and only exposing it via `getValidAccessToken()`.

---

## What's Done Well

- **AES-256-GCM encryption** of tokens at rest with random IV per encryption — correct and secure.
- **HMAC-SHA256 signed OAuth state** with constant-time comparison — CSRF-safe.
- **`Result<T>` error handling** throughout — no exceptions for control flow.
- **Rich domain value objects** (`TimeSlot`, `AvailabilityResult`, etc.) with validation in constructors.
- **`AvailabilityChecker`** is a pure static function — highly testable and timezone-aware.
- **Strong test coverage** for security flows (tampering, signature mismatch, legacy state).
- **MapStruct mapper** keeps Google API types out of the domain layer cleanly.

---

## Recommended Fix Priority

| # | Severity | Issue |
|---|----------|-------|
| 1 | **Critical** | Token refresh missing `client_id`/`client_secret` |
| 2 | **Critical** | Null refresh token overwrites valid refresh token |
| 3 | **High** | No HTTP timeouts on RestTemplate |
| 4 | **High** | `revokeAccess()` doesn't revoke from Google |
| 5 | **Medium** | 404 detection via string match |
| 6 | **Medium** | No pagination in `listEvents()` |
| 7 | **Medium** | Scope not updated on re-authorization |
| 8 | **Low** | Provider identification via class name |
| 9 | **Low** | Calendar client created per request |
| 10 | **Low** | `refreshAccessToken()` unnecessarily public |

---

## Files to Modify (if fixing)

- `integration/.../application/OAuthTokenService.java` — issues 1, 2, 3, 4, 7, 10
- `integration/.../application/GoogleOAuthService.java` — issue 4 (shared RestTemplate)
- `integration/.../infrastructure/google/GoogleCalendarService.java` — issues 5, 6, 9
- `integration/.../application/CalendarApplicationService.java` — issue 8
- `integration/.../domain/calendar/CalendarIntegration.java` — issue 8 (add `providerType()` method)

## Verification

Run all tests to confirm no regressions:
```
./gradlew :integration:test
```
