# Booking Module - Implementation Status

## Overview
Implementation of Booking Module following the plan in `docs/initial-plan.md`.

## Completed Stages

### ✅ Etap 4.1: Rich Domain Model
**Status:** COMPLETED (previous work)

- [x] Aggregate Root: `Appointment` with business logic
- [x] Value Objects: `TimeSlot`, `CustomerId`, `ServiceType`, `AppointmentStatus`
- [x] Domain Services: `BookingService`, `ReschedulingPolicy`, `AvailabilityChecker` (interface)
- [x] Domain Events: `AppointmentCreated`, `AppointmentRescheduled`, `AppointmentCancelled`, `AppointmentConfirmed`, `AppointmentCompleted`

**Files:**
- `domain/model/Appointment.java` - Aggregate root with business methods
- `domain/model/TimeSlot.java` - Value object for time ranges
- `domain/model/ServiceType.java` - Value object for service classification
- `domain/model/AppointmentStatus.java` - Enum for appointment states
- `domain/service/BookingService.java` - Domain service for booking orchestration
- `domain/service/ReschedulingPolicy.java` - Domain service for rescheduling rules
- `domain/service/AvailabilityChecker.java` - Interface for availability checking
- `domain/event/*.java` - Domain events for state changes

### ✅ Etap 4.2: Repository & Persistence
**Status:** COMPLETED (previous work)

- [x] `AppointmentRepository` - Spring Data JPA repository with custom queries
- [x] Event Store - `DomainEventStore` for audit trail
- [x] Outbox Pattern - `OutboxPublisher`, `OutboxMessage`, `OutboxProcessor` for reliable webhooks

**Files:**
- `repository/AppointmentRepository.java` - JPA repository with multi-tenancy support
- `infrastructure/eventstore/DomainEventStore.java` - Event store service
- `infrastructure/eventstore/StoredDomainEvent.java` - Event persistence entity
- `infrastructure/outbox/OutboxPublisher.java` - Outbox pattern publisher
- `infrastructure/outbox/OutboxMessage.java` - Outbox message entity
- `infrastructure/outbox/OutboxProcessor.java` - Background processor for outbox

### ✅ Etap 4.3: Application Services
**Status:** COMPLETED (this implementation)

#### Command Layer (Write Operations)
- [x] `CreateBookingCommand` - Command object for creating bookings
- [x] `RescheduleBookingCommand` - Command object for rescheduling
- [x] `CancelBookingCommand` - Command object for cancellations
- [x] `ConfirmBookingCommand` - Command object for confirmations
- [x] `BookingCommandHandler` - Handles all command execution

**Files:**
- `application/command/CreateBookingCommand.java`
- `application/command/RescheduleBookingCommand.java`
- `application/command/CancelBookingCommand.java`
- `application/command/ConfirmBookingCommand.java`
- `application/command/BookingCommandHandler.java`

#### Query Layer (Read Operations)
- [x] `AppointmentQueryService` - Comprehensive query service for read operations

**Files:**
- `application/query/AppointmentQueryService.java`

**Features:**
- Find by ID, tenant, customer, status
- Find upcoming, active, past appointments
- Date range queries with pagination
- Statistics (counts, aggregations)
- Source tracking (by call ID, calendar event ID)

#### Orchestration Service
- [x] `BookingApplicationService` - High-level facade for the booking module

**Files:**
- `application/BookingApplicationService.java`

**Features:**
- Unified API for command and query operations
- Availability checking integration
- Clean separation of concerns (CQRS pattern)

#### Infrastructure
- [x] `DefaultAvailabilityChecker` - Basic implementation of availability checking
- [x] `BookingDomainConfiguration` - Spring configuration for domain services

**Files:**
- `infrastructure/availability/DefaultAvailabilityChecker.java`
- `config/BookingDomainConfiguration.java`

**Notes:**
- `DefaultAvailabilityChecker` is a temporary implementation
- Will be replaced with calendar integration from Integration Module (Etap 3)
- Currently uses hardcoded business hours (9 AM - 5 PM, Monday-Friday)

## Architecture

### CQRS Pattern
The application layer follows Command Query Responsibility Segregation:

```
┌─────────────────────────────────────────────────────────────┐
│              BookingApplicationService (Facade)             │
├─────────────────────────────────────────────────────────────┤
│                                                             │
│  Commands (Write)            │       Queries (Read)         │
│  ──────────────────          │       ─────────────          │
│  BookingCommandHandler  ────►│  AppointmentQueryService     │
│  • CreateBooking             │  • findById()                │
│  • RescheduleBooking         │  • findByTenant()            │
│  • CancelBooking             │  • findUpcoming()            │
│  • ConfirmBooking            │  • findByDateRange()         │
│                              │  • countBy...()              │
│         │                    │         │                    │
│         ▼                    │         ▼                    │
│  ┌──────────────┐            │  ┌──────────────┐            │
│  │ Domain Model │            │  │ Repository   │            │
│  │ BookingService│           │  │              │            │
│  └──────────────┘            │  └──────────────┘            │
│         │                    │                              │
│         ▼                    │                              │
│  AppointmentApplicationService (Persistence Orchestrator)   │
│  • save() with event store & outbox                         │
└─────────────────────────────────────────────────────────────┘
```

### Layer Responsibilities

**Application Layer:**
- `BookingApplicationService` - Public API, delegates to commands/queries
- `BookingCommandHandler` - Executes commands, orchestrates domain services
- `AppointmentQueryService` - Read-side operations, optimized queries
- `AppointmentApplicationService` - Low-level persistence orchestration

**Domain Layer:**
- `Appointment` - Aggregate root with business logic
- `BookingService` - Domain service for booking operations
- `ReschedulingPolicy` - Business rules for rescheduling
- `AvailabilityChecker` - Interface for availability logic

**Infrastructure Layer:**
- `DefaultAvailabilityChecker` - Basic availability implementation
- `AppointmentRepository` - Data access
- Event Store & Outbox - Reliability patterns

## API Examples

### Creating a Booking
```java
CreateBookingCommand command = new CreateBookingCommand(
    tenantId,
    customerId,
    ServiceType.of("HAIRCUT", 30),
    TimeSlot.of(LocalDateTime.now().plusDays(1), Duration.ofMinutes(30)),
    "Jan Kowalski",
    "+48123456789",
    "jan@example.com",
    "call-123",
    "First time customer"
);

Result<Appointment> result = bookingApplicationService.createBooking(command);

if (result.isSuccess()) {
    Appointment appointment = result.getValue().orElseThrow();
    // Success - appointment created and events published
} else {
    String error = result.getError().orElse("Unknown error");
    // Handle error
}
```

### Rescheduling
```java
RescheduleBookingCommand command = new RescheduleBookingCommand(
    appointmentId,
    TimeSlot.of(LocalDateTime.now().plusDays(2), Duration.ofMinutes(30)),
    "Customer requested different time"
);

Result<Appointment> result = bookingApplicationService.rescheduleBooking(command);
```

### Querying Appointments
```java
// Find upcoming appointments
Page<Appointment> upcoming = bookingApplicationService.findUpcomingAppointments(
    tenantId,
    LocalDateTime.now(),
    PageRequest.of(0, 20, Sort.by("timeSlot.start"))
);

// Find by date range
Page<Appointment> inRange = bookingApplicationService.findAppointmentsByDateRange(
    tenantId,
    startDate,
    endDate,
    pageable
);

// Count by status
long scheduledCount = bookingApplicationService.countAppointmentsByTenantAndStatus(
    tenantId,
    AppointmentStatus.SCHEDULED
);
```

### Checking Availability
```java
List<TimeSlot> availableSlots = bookingApplicationService.findAvailableSlots(
    tenantId,
    LocalDate.now().plusDays(1),
    ServiceType.of("HAIRCUT", 30)
);
```

## Testing

### Build Status
✅ Module compiles successfully
```bash
./gradlew :booking:build -x test
BUILD SUCCESSFUL
```

### Unit Tests
Status: **TO BE IMPLEMENTED**

Recommended test coverage:
- [ ] Command handler tests (mock domain services)
- [ ] Query service tests (with in-memory H2)
- [ ] Domain model tests (business logic)
- [ ] Repository tests (Spring Data JPA tests)

### Integration Tests
Status: **TO BE IMPLEMENTED**

Recommended integration tests:
- [ ] End-to-end booking flow
- [ ] Event publishing verification
- [ ] Outbox pattern reliability

## Dependencies

```kotlin
dependencies {
    // Module dependencies
    implementation(project(":domain-core"))
    implementation(project(":tenant"))

    // Spring Boot
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-validation")

    // JSON
    implementation("com.fasterxml.jackson.core:jackson-databind")
    implementation("com.fasterxml.jackson.datatype:jackson-datatype-jsr310")

    // Database
    runtimeOnly("org.postgresql:postgresql")
}
```

## Next Steps

### Immediate (Required for MVP)
1. **Integration with Calendar Module** (from Etap 3)
   - Replace `DefaultAvailabilityChecker` with calendar-integrated implementation
   - Connect to Google Calendar API
   - Sync appointment creation/updates with calendar

2. **Integration with Tenant Module** (from Etap 1)
   - Get business hours from TenantConfiguration
   - Use tenant-specific service definitions
   - Apply tenant-specific rescheduling policies

3. **REST API Layer**
   - Create REST controllers for booking operations
   - Add DTOs and mappers
   - Implement validation and error handling

4. **Unit Tests**
   - Test command handlers
   - Test query services
   - Test domain logic

### Future Enhancements
- [ ] Booking conflicts resolution strategies
- [ ] Recurring appointments support
- [ ] Waitlist functionality
- [ ] Customer preferences tracking
- [ ] Advanced scheduling rules (breaks, buffer times)
- [ ] Multi-resource booking (staff, rooms)

## Migration Notes

### From DefaultAvailabilityChecker to Calendar Integration

When integrating with the calendar module, you'll need to:

1. Create `CalendarAvailabilityChecker` implementing `AvailabilityChecker`
2. Inject `CalendarIntegration` service
3. Inject `TenantRepository` for business hours
4. Replace the bean in `BookingDomainConfiguration`

Example:
```java
@Component
@Primary // Override default implementation
public class CalendarAvailabilityChecker implements AvailabilityChecker {
    private final CalendarIntegration calendarIntegration;
    private final TenantRepository tenantRepository;

    // Implementation using real calendar data
}
```

## Troubleshooting

### Common Issues

**Issue:** "Cannot find bean of type AvailabilityChecker"
**Solution:** Ensure `DefaultAvailabilityChecker` is in a package scanned by `@ComponentScan` in `BookingAutoConfiguration`

**Issue:** "TimeSlot has private access"
**Solution:** Use `TimeSlot.of()` static factory method instead of constructor

**Issue:** Repository method not found
**Solution:** Check `AppointmentRepository` interface, use Spring Data JPA naming conventions

## Deliverable Status

✅ **Etap 4.3 COMPLETED**

All deliverables from the plan achieved:
- ✅ BookingApplicationService (orchestration)
- ✅ Command handlers: CreateBooking, RescheduleBooking, CancelBooking
- ✅ Query services for views
- ✅ Full CQRS implementation
- ✅ Integration with event store and outbox
- ✅ Clean architecture with proper separation of concerns

The booking module is now ready for integration with other modules and REST API implementation.
