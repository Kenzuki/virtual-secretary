# Security Audit: Integration Module

## Executive Summary
This document outlines security vulnerabilities and improvements identified in the `@integration` module, specifically regarding the Google Calendar integration and OAuth token management.

## Findings

### 1. [Critical] Plain Text Token Storage
**Description:**
The `OAuthToken` entity currently stores `accessToken` and `refreshToken` as plain text in the database.
**Impact:**
If the database is compromised (e.g., via SQL injection or unauthorized access), attackers can gain persistent offline access to tenant calendars and data.
**Recommendation:**
- Implement encryption at rest for these columns.
- Use a JPA `AttributeConverter` with a strong encryption algorithm (e.g., AES-256-GCM) to encrypt tokens before writing to the database and decrypt them upon retrieval.
- Alternatively, integrate with a dedicated secrets manager (e.g., HashiCorp Vault, AWS Secrets Manager).

### 2. [High] Weak OAuth State Validation
**Description:**
The OAuth `state` parameter generation logic in `GoogleOAuthService` creates a state string using `Base64(TenantId + UUID)`.
**Impact:**
While it prevents basic CSRF, the lack of a cryptographic signature (HMAC) allows for potential tampering. An attacker could potentially craft a valid-looking state parameter if they can guess or observe the UUID generation pattern, potentially tricking a victim into linking their account to an attacker's context.
**Recommendation:**
- Add an HMAC-SHA256 signature to the state parameter.
- The state should be `Base64(Payload + "." + HMAC(Payload, SecretKey))`.
- Validate the signature upon the callback to ensure the state originated from this server and hasn't been modified.

### 3. [Medium] Unnecessary Attack Surface (Unused Dependency)
**Description:**
The build configuration includes `com.google.oauth-client:google-oauth-client-jetty`.
**Impact:**
This library is designed for client-side (installed) applications to spin up a local Jetty server for OAuth callbacks. It is not required for a server-side web application and introduces unnecessary code and potential vulnerabilities associated with the embedded server.
**Recommendation:**
- Remove the `com.google.oauth-client:google-oauth-client-jetty` dependency from `build.gradle.kts`.

### 4. [Low] Sensitive Information Leakage in Logs
**Description:**
The `GoogleCalendarService` logs the event summary during creation:
```java
logger.info("Creating event '{}' for tenant={}", request.summary(), tenantId);
```
**Impact:**
Event summaries often contain PII (Personally Identifiable Information) or sensitive business data (e.g., "Meeting with [Client Name]", "Interview with [Candidate]"). Logs are often stored with lower security controls than the database.
**Recommendation:**
- Redact sensitive fields from logs.
- Change the log message to: `logger.info("Creating event for tenant={}", tenantId);`

## Action Plan
1.  **Immediate:** Remove the unused dependency and sanitize logging statements.
2.  **Short-term:** Implement the `AttributeConverter` for token encryption.
3.  **Short-term:** Refactor `GoogleOAuthService` to use signed state parameters.
