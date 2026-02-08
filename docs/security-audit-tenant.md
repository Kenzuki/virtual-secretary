# Security Audit: Tenant Module

**Date:** February 8, 2026
**Module:** @tenant

## Executive Summary
This document outlines security findings and recommendations for the Tenant module, focusing on data protection, resource management, and tenant isolation.

## Findings & Recommendations

### 1. Sensitive Data Exposure in Logs
**Severity:** Medium
**Location:** 
- `com.worksphere.secretary.tenant.api.dto.CalendarIntegrationDto`
- `com.worksphere.secretary.tenant.domain.CalendarIntegration`

**Issue:**
The `CalendarIntegrationDto` is a Java Record, which by default generates a `toString()` method that includes all field values. This means the `refreshToken` could be inadvertently written to application logs if the object is logged. Similarly, the domain value object `CalendarIntegration` should ensure its `toString` implementation does not leak secrets.

**Recommendation:**
Override the `toString()` method in both the DTO and Domain classes to mask the `refreshToken`.

```java
// Example for CalendarIntegrationDto
@Override
public String toString() {
    return "CalendarIntegrationDto[" +
            "provider=" + provider +
            ", calendarId='" + calendarId + "'" +
            ", refreshToken='" + (refreshToken != null ? "***" : "null") + "'" +
            ", enabled=" + enabled +
            ']';
}
```

### 2. Resource Exhaustion / Denial of Service (DoS) Prevention
**Severity:** Medium
**Location:** `com.worksphere.secretary.tenant.domain.TenantConfiguration`

**Issue:**
The `addFaqEntry` and `addService` methods in the `TenantConfiguration` aggregate root do not enforce limits on the size of the collections they manage. A malicious or compromised tenant context could theoretically add an unlimited number of entries, leading to memory exhaustion or database performance degradation (large JSONB objects).

**Recommendation:**
Enforce hard limits on the number of items allowed in these collections within the domain logic.

**Proposed Constraints:**
- **FAQ Entries:** Max 50 entries per tenant.
- **Services:** Max 100 services per tenant.
- **FAQ Content:** 
    - Question length: Max 255 characters.
    - Answer length: Max 1000 characters.

```java
public void addFaqEntry(String question, String answer) {
    if (faqEntries.size() >= 50) {
        throw new IllegalStateException("Maximum number of FAQ entries (50) reached");
    }
    // ... validation for string lengths ...
    this.faqEntries.put(question, answer);
}
```

### 3. Tenant Context Cleanup
**Severity:** High
**Location:** Usage of `com.worksphere.secretary.tenant.application.TenantContext`

**Issue:**
The `TenantContext` relies on `ThreadLocal` to store the current tenant ID. If this context is not rigorously cleared after every request processing, it can lead to "tenant bleeding," where one tenant's request context leaks into the next request processed by the same thread.

**Recommendation:**
Ensure that there is a global filter or interceptor (e.g., a Spring `HandlerInterceptor` or Servlet `Filter`) that guarantees `TenantContext.clear()` is called in a `finally` block at the end of every request lifecycle, regardless of success or failure.

### 4. Input Validation Defense-in-Depth
**Severity:** Low
**Location:** `com.worksphere.secretary.tenant.api.dto` vs Domain Entities

**Issue:**
While DTOs have Jakarta Validation annotations (`@NotNull`, `@Size`), the domain entities should self-validate to ensure invariant consistency.

**Recommendation:**
Ensure all domain entities (`ServiceDefinition`, `BusinessHours`) enforce their own constraints (e.g., checking for nulls, negative prices, empty strings) in their constructors or factory methods, acting as a second layer of defense.

---
*End of Report*
