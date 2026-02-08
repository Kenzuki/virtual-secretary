# Security Audit - Booking Module

**Date:** February 8, 2026
**Module:** `@booking`
**Status:** 🔴 Critical Issues Found

## Executive Summary
A security review of the Booking module has identified significant vulnerabilities related to **Multi-tenancy Isolation** and **Broken Object Level Authorization (BOLA/IDOR)**. Immediate remediation is required to ensure data privacy and prevent unauthorized access between tenants.

## Findings

### 🔴 Critical: Broken Tenant Isolation (IDOR)

**Description:**
Several Command and Query operations do not verify that the requested resource belongs to the acting Tenant. This allows a user from one tenant to access or modify appointments of another tenant simply by guessing or knowing the UUID.

**Affected Components:**
1.  **Command Handlers (`BookingCommandHandler.java`)**
    *   `RescheduleBookingCommand`
    *   `CancelBookingCommand`
    *   `ConfirmBookingCommand`
    *   **Issue:** These commands rely solely on `appointmentId` to load the aggregate. There is no verification that the loaded appointment belongs to the tenant initiating the command.
    *   **Vulnerable Code:**
        ```java
        // In handle(RescheduleBookingCommand), handle(CancelBookingCommand), etc.
        Appointment appointment = appointmentRepository.findById(command.appointmentId())
                .orElse(null);
        // Missing check: if (!appointment.getTenantId().equals(currentTenantId)) ...
        ```

2.  **Query Service (`AppointmentQueryService.java`)**
    *   **Issue:** The service exposes methods that retrieve data across the entire database without tenant filtering.
    *   **Vulnerable Methods:**
        *   `findById(UUID appointmentId)` -> calls generic `findById`
        *   `findBySourceCallId(String sourceCallId)` -> no tenant filter
        *   `findByCalendarEventId(String calendarEventId)` -> no tenant filter

### 🟠 High: Dangerous Repository Methods

**Description:**
The `CustomerRepository` exposes methods that search the global database, bypassing tenant isolation. While potentially necessary for internal system processes, they pose a high risk if used in tenant-facing features.

**Affected Components:**
*   `CustomerRepository.java`
    *   `findByPhoneNumber(String phoneNumber)`
    *   `findByEmail(String email)`

**Risk:**
If a tenant adds a customer who already exists in another tenant (e.g., by phone number), improper use of these methods could leak the existence of that customer or incorrectly link profiles across tenants.

### 🟡 Medium: PII in Outbox & Events

**Description:**
Domain events containing PII (Name, Phone, Email) are serialized into JSON and stored in plain text within the `outbox_messages` and `domain_events` tables.

**Affected Components:**
*   `OutboxMessage.java`
*   Domain Events (e.g., `AppointmentCreated`, `AppointmentRescheduled`)

**Risk:**
Database dumps or unauthorized access to these tables will expose unencrypted customer PII.

---

## Remediation Plan

### 1. Enforce Tenant Isolation in Commands

**Action:** Update all modification commands to include `tenantId` and enforce ownership checks.

**Step 1: Update Command Records**
Add `tenantId` to the command structures.

```java
public record RescheduleBookingCommand(
    UUID tenantId, // ADD THIS
    UUID appointmentId,
    TimeSlot newTimeSlot,
    String reason
) { ... }
```
*(Repeat for `CancelBookingCommand` and `ConfirmBookingCommand`)*

**Step 2: Update Command Handler**
Modify `BookingCommandHandler` to use tenant-scoped lookups.

```java
// Example for Reschedule
public Result<Appointment> handle(RescheduleBookingCommand command) {
    // Secure lookup: enforces that ID and TenantID match
    Appointment appointment = appointmentRepository.findByIdAndTenantId(
            command.appointmentId(), 
            command.tenantId()
    ).orElse(null);

    if (appointment == null) {
        // Returns generic not found, masking existence in other tenants
        return Result.failure("Appointment not found"); 
    }
    // ... continue with logic
}
```

### 2. Secure Query Service

**Action:** Deprecate global lookups and replace them with tenant-scoped methods.

**Update `AppointmentQueryService.java`:**

```java
// Secure replacement
public Optional<Appointment> findById(UUID tenantId, UUID appointmentId) {
    return appointmentRepository.findByIdAndTenantId(appointmentId, tenantId);
}

public List<Appointment> findBySourceCallId(UUID tenantId, String sourceCallId) {
    // Requires new repository method: findByTenantIdAndSourceCallId
    return appointmentRepository.findByTenantIdAndSourceCallId(tenantId, sourceCallId);
}
```

### 3. Review Repository Usage

**Action:**
*   Audit all usages of `CustomerRepository.findByPhoneNumber` and ensure they are strictly for internal system logic (if any).
*   For all tenant-initiated actions, enforce usage of `findByTenantIdAndPhoneNumber`.

### 4. PII Protection (Long Term)

**Action:**
*   Implement a mechanism to mask or encrypt the `payload` column in `outbox_messages` and `domain_events`.
*   Ensure logs do not print full PII objects (check `toString()` implementations on Domain Events).
