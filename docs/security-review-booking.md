# Security Review: Booking Module

**Date:** February 20, 2026
**Scope:** `@booking/**`
**Reviewer:** Gemini CLI

## Executive Summary

A security review of the `booking` module has identified significant vulnerabilities regarding **Data Protection** and **Tenant Isolation**. While the module implements an encryption utility (`EncryptedStringConverter`) and general multi-tenancy patterns, critical PII (Personally Identifiable Information) remains unencrypted, and a specific data access method bypasses tenant isolation checks.

## Critical Findings

### 1. Plaintext PII Storage
**Severity:** **HIGH**
**Location:** `Customer.java`, `Appointment.java`

*   **Issue:** Customer sensitive information (Name, Phone Number, Email) is stored in plaintext in the `customers` and `appointments` tables.
    *   `Customer.java`: `name`, `phoneNumber`, `email`
    *   `Appointment.java`: `customerName`, `customerPhone`, `customerEmail`
*   **Impact:** In the event of a database compromise or unauthorized access (e.g., SQL Injection in another module, backup leakage), all customer contact details are immediately exposed. This violates "Defense in Depth" and potentially data privacy regulations (GDPR/CCPA).
*   **Mitigation:** Apply the existing `EncryptedStringConverter` to these fields or use database-level encryption (TDE).
    ```java
    @Convert(converter = EncryptedStringConverter.class)
    private String phoneNumber;
    ```
    *Note: Encrypting searchable fields like `phoneNumber` will impact the ability to perform exact lookups (`findByPhoneNumber`). A "blind index" (hashed version of the phone number) should be added for lookups if encryption is applied.*

### 2. Broken Tenant Isolation in Repository
**Severity:** **HIGH**
**Location:** `AppointmentRepository.java`, `AppointmentQueryService.java`

*   **Issue:** The method `findByCustomerId` is not scoped by `tenantId`.
    ```java
    // AppointmentRepository.java
    Page<Appointment> findByCustomerId(UUID customerId, Pageable pageable);
    ```
    While `Customer` entities likely belong to a tenant, an `Appointment` also has a `tenantId`. If a malicious actor guesses a `customerId` (or if `customerId` is shared/leaked), they can retrieve appointments for that customer regardless of which tenant is currently authenticated.
*   **Impact:** Cross-tenant data leakage (IDOR). A tenant admin could potentially view appointments for a customer that occurred in a different tenant environment.
*   **Mitigation:** Update the repository method to enforce tenant isolation:
    ```java
    Page<Appointment> findByTenantIdAndCustomerId(UUID tenantId, UUID customerId, Pageable pageable);
    ```

## Medium Findings

### 3. Hardcoded Encryption Key Fallback
**Severity:** **MEDIUM**
**Location:** `EncryptedStringConverter.java`

*   **Issue:** The encryption converter falls back to a hardcoded key (`DEV_FALLBACK_KEY_B64`) if the environment variable `PAYLOAD_ENCRYPTION_KEY` is missing.
    ```java
    private static final String DEV_FALLBACK_KEY_B64 = "ZGV2LW9ubHkta2V5LW5vdC1mb3ItcHJvZHVjdGlvbiE=";
    // ...
    String base64Key = (envKey != null && !envKey.isBlank()) ? envKey : DEV_FALLBACK_KEY_B64;
    ```
*   **Impact:** "Fail Open" security configuration. If a production deployment accidentally omits the environment variable, the system silently proceeds using a known, public key. Any data encrypted this way is effectively plaintext to an attacker who knows this source code.
*   **Mitigation:** Throw an `IllegalStateException` if the key is missing and the active profile is not `dev` or `test`. Do not fallback to a hardcoded key in production-like environments.

### 4. Missing Webhook Signature Verification
**Severity:** **MEDIUM**
**Location:** `HttpWebhookSender.java`

*   **Issue:** Webhooks are sent via POST to a configured URL without any cryptographic signature (e.g., HMAC-SHA256).
*   **Impact:** The recipient system (the Tenant's server) cannot verify that the webhook actually originated from the Booking Module. An attacker could spoof webhooks to the tenant's system to trigger false updates or process fake events.
*   **Mitigation:** Implement `X-Hub-Signature` or similar header containing an HMAC of the payload using a shared secret.

## Low / Informational Findings

### 5. Dormant SSRF Vulnerability
**Severity:** **LOW**
**Location:** `HttpWebhookSender.java`

*   **Issue:** The code contains a comment: `// In a real implementation, this would fetch the webhook URL from tenant configuration`.
*   **Impact:** If this is implemented as described without validation, it will introduce a Server-Side Request Forgery (SSRF) vulnerability, allowing tenants to make the server attack internal infrastructure (e.g., metadata services, internal databases).
*   **Mitigation:** When implementing tenant-configurable webhooks, ensure strict validation of the target URL (block private IP ranges, localhost, and cloud metadata IPs).

## Recommendations Plan

1.  **Immediate Action:** Refactor `AppointmentRepository` to use `findByTenantIdAndCustomerId`.
2.  **Encryption Strategy:** Decide on PII encryption strategy. If `phoneNumber` is used for lookups, implement a hashed `phoneNumberIndex` column for searching and encrypt the actual `phoneNumber` column.
3.  **Configuration Safety:** Modify `EncryptedStringConverter` to crash on startup if `PAYLOAD_ENCRYPTION_KEY` is missing in non-dev profiles.
