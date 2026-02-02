# ADR 003: Centralized Database Migrations in api-gateway

**Status:** Accepted
**Date:** 2026-02-02
**Context:** Refactoring booking module migrations to follow project architecture patterns

---

## Decision

All production database migrations are centralized in the `api-gateway` module, regardless of which domain module they belong to.

---

## Context

During implementation of the booking module (Stage 4.2), migrations were initially placed in the `booking/src/main/resources/db/migration/` directory. This created an architectural inconsistency because:

1. **Existing pattern:** All other domain modules (tenant, knowledge, integration) have their migrations in `api-gateway/db/migration/`
2. **Version collision risk:** Both api-gateway and booking had V1, V2, V3 migrations, causing Flyway version conflicts
3. **Execution complexity:** Unclear which module executes which migrations

---

## Architecture Pattern

### Centralized Migration Management

```
api-gateway/src/main/resources/db/migration/
├── V1__init_schema.sql                       (tenant domain)
├── V2__extend_tenant_schema.sql              (tenant domain)
├── V3__knowledge_entries.sql                 (knowledge domain)
├── V4__oauth_tokens.sql                      (integration domain)
├── V5__add_timezone_and_slot_interval.sql    (tenant domain)
├── V6__create_appointments_table.sql         (booking domain) ✨
├── V7__create_domain_events_table.sql        (booking domain) ✨
└── V8__create_outbox_messages_table.sql      (booking domain) ✨
```

### Module Structure

```
booking/
├── src/main/java/                   (domain logic, repositories, services)
├── src/main/resources/
│   └── (NO db/migration directory)  (migrations in api-gateway)
├── src/test/resources/
│   └── application-test.yml         (test configuration only)
└── build.gradle.kts                 (NO Flyway dependencies)
```

---

## Migration Details

### V6: Appointments Table (Booking Domain)
- **Purpose:** Core appointments aggregate
- **Tables:** `appointments`
- **Features:** Multi-tenant isolation, calendar integration, optimistic locking
- **Indexes:** tenant_id, status, start_time, composite indexes

### V7: Domain Events Table (Event Sourcing)
- **Purpose:** Event store for audit trail and event sourcing
- **Tables:** `domain_events`
- **Features:** Aggregate tracking, event replay capability
- **Indexes:** tenant_id, aggregate, occurred_on, event_type

### V8: Outbox Messages Table (Outbox Pattern)
- **Purpose:** Reliable webhook delivery using Transactional Outbox Pattern
- **Tables:** `outbox_messages`
- **Features:** At-least-once delivery, retry mechanism, dead letter queue
- **Indexes:** status, scheduled_at, composite status+scheduled_at

---

## Rationale

### Why Centralized Migrations?

1. **Single Execution Point**
   - Only api-gateway runs as a Spring Boot application
   - Clear, predictable migration execution order
   - No risk of version conflicts

2. **Consistency with Modular Monolith**
   - Domain modules are libraries, not applications
   - Shared infrastructure (database) = centralized management
   - Domain separation through logical boundaries, not physical

3. **Operational Simplicity**
   - One Flyway configuration to manage
   - Single migration history table
   - Easier debugging and rollback

4. **Follows Established Pattern**
   - `knowledge` module tables → defined in api-gateway V3
   - `integration` module tables → defined in api-gateway V4
   - `booking` module tables → defined in api-gateway V6-V8

---

## Consequences

### Positive

✅ **No version conflicts:** Sequential versioning (V1-V8)
✅ **Predictable execution:** All migrations run when api-gateway starts
✅ **Simplified dependencies:** Module libraries don't need Flyway
✅ **Clear ownership:** api-gateway owns infrastructure setup
✅ **Consistent with architecture:** Modular monolith = shared database

### Negative

❌ **Migration proximity:** Migrations are not co-located with domain code
❌ **Cross-module awareness:** api-gateway must know about domain schemas
❌ **Future extraction:** If modules become microservices, migrations must be split

### Mitigation

- **Clear naming:** Migration files clearly indicate domain (e.g., `V6__create_appointments_table.sql`)
- **Comments:** Each migration has header comment identifying the domain module
- **Documentation:** This ADR documents the relationship between migrations and modules
- **Future-proof:** Migrations can be moved when/if modules are extracted to separate services

---

## Changes Made

### Files Created
- `api-gateway/src/main/resources/db/migration/V6__create_appointments_table.sql`
- `api-gateway/src/main/resources/db/migration/V7__create_domain_events_table.sql`
- `api-gateway/src/main/resources/db/migration/V8__create_outbox_messages_table.sql`

### Files Deleted
- `booking/src/main/resources/db/migration/V1__create_appointments_table.sql`
- `booking/src/main/resources/db/migration/V2__create_domain_events_table.sql`
- `booking/src/main/resources/db/migration/V3__create_outbox_messages_table.sql`
- `booking/src/main/resources/application.yml`

### Files Modified
- `booking/build.gradle.kts` - Removed Flyway dependencies (`flyway-core`, `flyway-database-postgresql`)

---

## Verification

### Build Status
✅ Booking module compiles successfully without Flyway dependencies
✅ Full project build succeeds
✅ No compilation errors or warnings

### Migration Sequence
```
V1 → tenants, users, api_keys
V2 → business_hours, services
V3 → knowledge_entries (pgvector)
V4 → oauth_tokens
V5 → tenant extensions (timezone, slot_interval)
V6 → appointments (booking domain)
V7 → domain_events (event sourcing)
V8 → outbox_messages (outbox pattern)
```

---

## Alternatives Considered

### Alternative 1: Per-Module Migrations with Namespaced Versions
```
api-gateway: V001__api_gateway_init.sql
tenant:      V002__tenant_schema.sql
booking:     V003__booking_appointments.sql
```

**Rejected:** Requires extensive refactoring of existing migrations (V1-V5)

### Alternative 2: Multiple Flyway Locations
```yaml
spring.flyway.locations:
  - classpath:db/migration/api-gateway
  - classpath:db/migration/tenant
  - classpath:db/migration/booking
```

**Rejected:** Still requires version coordination and doesn't solve proximity issue

### Alternative 3: Separate Database Per Module
**Rejected:** Contradicts modular monolith architecture and adds distributed transaction complexity

---

## References

- [Flyway Documentation](https://flywaydb.org/documentation/)
- [Modular Monolith Architecture](https://www.kamilgrzybek.com/blog/posts/modular-monolith-primer)
- [Outbox Pattern](https://microservices.io/patterns/data/transactional-outbox.html)
- [Event Sourcing](https://martinfowler.com/eaaDev/EventSourcing.html)

---

## Related ADRs

- `high-level-architecture.md` - Overall system architecture (Modular Monolith approach)
- `docs/initial-plan.md` - Stage 4.2: Booking Module - Repository & Persistence