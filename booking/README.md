# Booking Module

Module for managing appointment bookings with rich domain model, event sourcing, and reliable webhook delivery.

## Architecture

This module implements **Domain-Driven Design (DDD)** with the following components:

### Domain Layer (`domain`)
- **Aggregate Root**: `Appointment` - encapsulates all business logic for appointment lifecycle
- **Value Objects**: `TimeSlot`, `CustomerId`, `ServiceType`, `AppointmentStatus`, `AppointmentId`
- **Domain Services**: `BookingService`, `ReschedulingPolicy`, `AvailabilityChecker`
- **Domain Events**: `AppointmentCreated`, `AppointmentRescheduled`, `AppointmentCancelled`, `AppointmentConfirmed`, `AppointmentCompleted`

### Repository Layer (`repository`)
- **AppointmentRepository**: Spring Data JPA repository with multi-tenancy support
- Query methods for finding appointments by tenant, status, time range, customer, etc.
- Conflict detection for double-booking prevention

### Application Layer (`application`)
- **AppointmentApplicationService**: Orchestrates persistence, event storage, and webhook publishing
- Transactional boundary for saving appointments with events

### Infrastructure Layer (`infrastructure`)

#### Event Store (`infrastructure/eventstore`)
Implements event sourcing pattern for audit trail and potential event replay:
- **StoredDomainEvent**: Persistent entity for domain events
- **DomainEventStoreRepository**: Repository for event storage
- **DomainEventStore**: Service for storing and retrieving domain events

#### Outbox Pattern (`infrastructure/outbox`)
Implements transactional outbox pattern for reliable webhook delivery:
- **OutboxMessage**: Entity representing a message to be sent
- **OutboxMessageRepository**: Repository for outbox messages
- **OutboxPublisher**: Publishes domain events to outbox
- **OutboxProcessor**: Background job that polls and processes pending messages
- **WebhookSender**: Interface for webhook delivery (HTTP implementation provided)

## Key Features

### 1. Rich Domain Model
The `Appointment` aggregate encapsulates all business rules:
```java
appointment.reschedule(newTimeSlot);  // Returns Result<Appointment>
appointment.cancel(reason);
appointment.confirm();
appointment.complete();
appointment.markNoShow();
```

### 2. Multi-Tenancy
All queries and operations are tenant-scoped for data isolation:
```java
repository.findByIdAndTenantId(id, tenantId);
repository.findActiveAppointmentsByTenantId(tenantId);
```

### 3. Event Sourcing
All domain events are stored in `domain_events` table:
- Full audit trail of all changes
- Enables event replay for debugging
- Foundation for future CQRS implementation

### 4. Reliable Webhooks (Outbox Pattern)
Ensures webhooks are delivered even if external systems are temporarily unavailable:
- Events are first stored in database (transactionally)
- Background processor sends webhooks asynchronously
- Automatic retry with exponential backoff
- Dead letter queue for failed messages

## Database Schema

### appointments
Stores appointment data with JPA entity mapping.

### domain_events
Stores all domain events for audit trail:
- `event_id`: UUID
- `tenant_id`: For multi-tenancy
- `aggregate_type`: "Appointment"
- `aggregate_id`: Appointment ID
- `event_type`: "AppointmentCreated", etc.
- `event_data`: Serialized event (JSON)
- `occurred_on`: When event occurred
- `stored_on`: When event was stored

### outbox_messages
Stores messages for webhook delivery:
- `message_id`: UUID
- `tenant_id`: For multi-tenancy
- `event_type`: Type of event
- `payload`: Serialized event (JSON)
- `status`: PENDING, PROCESSING, PROCESSED, FAILED
- `retry_count`: Number of retry attempts
- `scheduled_at`: When to process next
- `last_error`: Error message if failed

## Usage

### Creating an Appointment
```java
@Autowired
private AppointmentApplicationService appointmentService;

// Create appointment
Appointment appointment = Appointment.create(
    tenantId,
    customerId,
    serviceType,
    timeSlot,
    "John Doe",
    "+48123456789",
    "john@example.com",
    "call-123"
);

// Save and publish events
appointmentService.save(appointment);
```

This will:
1. Save the appointment to database
2. Store domain events in event store
3. Publish events to outbox for webhook delivery
4. Clear events from aggregate

### Rescheduling
```java
Appointment appointment = repository.findById(id).orElseThrow();
Result<Appointment> result = appointment.reschedule(newTimeSlot);

if (result.isSuccess()) {
    appointmentService.save(result.getValue());
}
```

### Querying
```java
// Find active appointments for a tenant
List<Appointment> active = repository.findActiveAppointmentsByTenantId(tenantId);

// Find upcoming appointments in date range
List<Appointment> upcoming = repository.findUpcomingAppointments(
    tenantId,
    LocalDateTime.now(),
    LocalDateTime.now().plusDays(7)
);

// Check for conflicts
boolean hasConflict = repository.hasConflictingAppointment(
    tenantId,
    startTime,
    endTime
);
```

## Configuration

### Application Properties
```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/virtual_secretary
    username: postgres
    password: postgres

webhooks:
  base-url: http://localhost:5678/webhook
```

### Webhook Delivery
The `OutboxProcessor` runs every 10 seconds to process pending messages.
Configure the webhook base URL via `webhooks.base-url` property.

## Testing

Run tests with:
```bash
./gradlew :booking:test
```

Tests use H2 in-memory database for fast execution.

## Dependencies

- Spring Boot 4.0
- Spring Data JPA
- PostgreSQL (production)
- H2 (tests)
- Flyway (migrations)
- Jackson (event serialization)

## Future Enhancements

1. **CQRS**: Separate read models for complex queries
2. **Event Replay**: Rebuild aggregate state from events
3. **Saga Pattern**: Coordinate distributed transactions
4. **Message Queue**: Replace HTTP webhooks with Kafka/RabbitMQ
5. **Multi-language Events**: Support for event versioning
