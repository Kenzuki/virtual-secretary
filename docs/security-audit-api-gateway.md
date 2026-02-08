# Security Audit: @api-gateway Module

**Date:** February 8, 2026
**Module:** api-gateway
**Status:** Review Complete

## Executive Summary
A security review of the `@api-gateway` module identified several issues ranging from critical hardcoded credentials to missing implementation of planned security features like rate limiting.

## Findings

### 1. Hardcoded API Key (Critical)
*   **Location:** `src/main/java/com/worksphere/secretary/infrastructure/security/ApiKeyAuthenticationService.java`
*   **Issue:** The service uses a hardcoded API key (`sk_demo_12345`) for authentication. This bypasses the database-backed security model defined in the schema.
*   **Risk:** If deployed to production, this allows unauthorized access to the API using a known key.
*   **Recommendation:** 
    *   Remove the hardcoded fallback.
    *   Implement database lookup using the `api_keys` table (created in `V1__init_schema.sql`).
    *   Ensure the service checks the `key_hash` column rather than storing plain text keys.

### 2. Missing Rate Limiting Implementation (High)
*   **Location:** `src/main/java/com/worksphere/secretary/infrastructure/config/ApiProperties.java` (Configuration)
*   **Issue:** While configuration properties for rate limiting (`api.rate-limiting.*`) exist, there is no corresponding filter or interceptor in the codebase to enforce these limits.
*   **Risk:** The API is vulnerable to:
    *   Brute-force attacks against authentication endpoints.
    *   Denial of Service (DoS) attacks by flooding the service with requests.
*   **Recommendation:** 
    *   Implement a `RateLimitingFilter` (using a library like Bucket4j).
    *   Configure limits based on IP address or API key (if authenticated).

### 3. WebSocket Security (Medium)
*   **Location:** `src/main/java/com/worksphere/secretary/config/WebSocketConfig.java`
*   **Issue:** The WebSocket configuration uses `setAllowedOrigins("*")`, allowing connections from any origin.
*   **Risk:** Cross-Site WebSocket Hijacking (CSWSH). A malicious site could initiate a WebSocket connection to your server on behalf of a victim user.
*   **Recommendation:** 
    *   Restrict allowed origins to trusted domains (e.g., your frontend domain, Twilio's IP ranges if applicable).
    *   For Twilio Media Streams, validate the `X-Twilio-Signature` during the handshake or initial connection phase.

### 4. Plain Text API Key Comparison (Medium)
*   **Location:** `ApiKeyAuthenticationService.java`
*   **Issue:** The current logic (and potential future implementation) implies comparing API keys in plain text.
*   **Risk:** If the database is compromised, all API keys are exposed.
*   **Recommendation:** 
    *   Store API keys as SHA-256 hashes in the `api_keys` table.
    *   When a request comes in, hash the provided key and compare it against the stored hash.

## Proposed Implementation Plan

### Phase 1: Critical Fixes
1.  **Secure API Key Authentication:**
    *   Create a JPA Repository for `ApiKey` entity.
    *   Update `ApiKeyAuthenticationService` to hash input keys and query the repository.
    *   Remove hardcoded `sk_demo_12345`.

2.  **Implement Rate Limiting:**
    *   Add `bucket4j-core` dependency.
    *   Create `RateLimitService` to manage buckets (stored in memory or Redis).
    *   Add `RateLimitingFilter` to the security chain.

### Phase 2: Hardening
3.  **WebSocket Hardening:**
    *   Update `WebSocketConfig` to check `allowedOrigins` from `ApiProperties`.
    *   Implement handshake interceptor for additional validation.
