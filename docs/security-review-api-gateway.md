# Security Review: API Gateway Module

**Date:** February 20, 2026
**Scope:** `@api-gateway/**`
**Reviewer:** Gemini CLI

## Executive Summary

A security review of the `api-gateway` module has identified **CRITICAL** configuration vulnerabilities that would leave the production environment largely unauthenticated. While the code implements security mechanisms (API Key filters, Tenant Context), the default configuration combined with the production profile settings results in these mechanisms being disabled or bypassed.

## Critical Findings

### 1. Authentication Disabled in Production
**Severity:** **CRITICAL**
**Location:** `src/main/resources/application.yml`, `src/main/resources/application-prod.yml`, `SecurityConfiguration.java`

*   **Issue:** The base `application.yml` sets `api.security.require-api-key: false` (intended for development). The `application-prod.yml` file **does not override** this setting.
*   **Impact:** In the `SecurityConfiguration` class, the `configure(HttpSecurity http)` method uses this property:
    ```java
    if (apiProperties.security().requireApiKey()) {
        auth.anyRequest().authenticated();
    } else {
        auth.anyRequest().permitAll(); // <--- Executed in PROD
    }
    ```
    This results in all API endpoints being `permitAll()` in production.
*   **Mitigation:** Explicitly set `api.security.require-api-key: true` in `application-prod.yml`.

### 2. Unprotected Tenant Management Endpoints
**Severity:** **CRITICAL**
**Location:** `TenantController.java`

*   **Issue:** Due to Finding #1, the `TenantController` endpoints are publicly accessible.
    *   `POST /api/tenants` (Create Tenant): Does not require authentication in the controller code.
    *   `GET /api/tenants` (List Tenants): Does not require authentication in the controller code.
    *   `PUT /api/tenants/{id}`: Does not perform ownership checks (IDOR), relying solely on the compromised `SecurityConfiguration`.
*   **Impact:** An attacker can list all tenants, modify their configurations, or create new tenants without any credentials.
*   **Mitigation:** Enable authentication (Finding #1) AND implement role-based access control (RBAC). `listTenants` should be restricted to a SUPER_ADMIN role, not accessible to regular tenants.

## High Findings

### 3. WebSocket Security Bypass
**Severity:** **HIGH**
**Location:** `TwilioWebSocketHandshakeInterceptor.java`, `application-prod.yml`

*   **Issue:** The `application-prod.yml` configuration defeats the Cross-Site WebSocket Hijacking (CSWSH) protection logic.
    *   Code Logic:
        ```java
        if (isOriginAllowed(origin)) return true; // Allowed if origin is in allowlist
        ```
    *   Configuration (`application-prod.yml`):
        ```yaml
        api:
          web-socket:
            allowed-origins: "*"          # <--- WILDCARD
            reject-browser-origins: true
        ```
*   **Impact:** Even though `reject-browser-origins` is `true`, the `allowed-origins: "*"` setting causes `isOriginAllowed()` to return `true` for *any* origin. This allows malicious sites to connect to the WebSocket endpoint from a victim's browser.
*   **Mitigation:** In `application-prod.yml`, `api.web-socket.allowed-origins` must NOT be `*`. It should be empty (if only server-to-server Twilio connections are expected, as Twilio sends no Origin header) or a specific list of trusted domains.

## Medium Findings

### 4. Sensitive Metrics Exposure
**Severity:** **MEDIUM**
**Location:** `application-prod.yml`

*   **Issue:** Prometheus metrics are exposed publicly.
    ```yaml
    management:
      endpoints:
        web:
          exposure:
            include: health,metrics,prometheus
    ```
*   **Impact:** Leakage of JVM metrics, operational data, and potentially business throughput info to anyone who can access the endpoint.
*   **Mitigation:** Restrict `actuator` endpoints using Spring Security (e.g., require a specific ADMIN role or IP whitelist) or disable exposure in production.

### 5. Missing Role-Based Access Control (RBAC)
**Severity:** **MEDIUM**
**Location:** All Controllers

*   **Issue:** The system relies primarily on "Authentication" (having a valid API key). Once authenticated, a key holder has `ROLE_TENANT`.
*   **Impact:** There is no distinction between a "System Admin" and a "Tenant". Any Tenant can theoretically call endpoints intended for system administration (like `listTenants`) if they know the URL, although `listTenants` implementation currently dumps all tenants.
*   **Mitigation:** Introduce scopes or roles (e.g., `ROLE_ADMIN`, `ROLE_TENANT`). Ensure `TenantController` administrative methods require `ROLE_ADMIN`.

## Low / Informational Findings

### 6. Weak API Key Hashing
**Severity:** **LOW**
**Location:** `ApiKeyHasher.java`

*   **Issue:** API keys are hashed using SHA-256 without a salt.
*   **Impact:** While better than plaintext, if the database is leaked, rainbow table attacks are possible. However, since API keys are typically high-entropy random strings (unlike passwords), this is less critical.
*   **Mitigation:** Use a dedicated password hashing algorithm like Argon2 or BCrypt, or at least salt the SHA-256 hash.

### 7. CORS Configuration Inheritance
**Severity:** **INFO**
**Location:** `application.yml` -> `application-prod.yml`

*   **Issue:** `application-prod.yml` does not override `api.cors.allowed-origins`. It inherits `http://localhost:3000,http://localhost:5173`.
*   **Impact:** If the production frontend is hosted on a real domain, CORS will block legitimate browser requests. This is a functional issue that fails securely (blocks access), but likely needs configuration.

### 8. Hardcoded Secrets in Dev Profile
**Severity:** **INFO**
**Location:** `DevDataSeeder.java`

*   **Issue:** Hardcoded API key `sk_demo_12345`.
*   **Status:** Acceptable as it is guarded by `@Profile("dev")`.

## Recommendations Plan

1.  **Immediate Fix:** Create a `V1.1__security_patch` PR (or apply immediately) to set `api.security.require-api-key: true` in `application-prod.yml`.
2.  **WebSocket Fix:** Change `allowed-origins` to an empty list `[]` or specific domains in `application-prod.yml`.
3.  **Refactor:** Implement RBAC for `TenantController`.
