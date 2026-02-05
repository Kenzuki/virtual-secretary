# Booking Module

Module responsible for customer management and appointment booking.

## Key Components (Etap 9.3)

### Customer Management

**Customer Aggregate** - Tracks customer information and booking history:
- UUID id, tenantId
- name, phoneNumber (unique per tenant), email
- createdAt, lastContactAt

**Find-or-Create Logic** (in CreateBookingAction):
1. Search by phone number (primary key)
2. Fallback to email search
3. Create new customer if not found
4. Update contact info and `last_contact_at` on each interaction

### Repository

**CustomerRepository** - JPA repository for customer persistence:
- `findByTenantIdAndPhoneNumber()`
- `findByTenantIdAndEmail()`
- Ensures phone number uniqueness per tenant

### Database Schema

```sql
CREATE TABLE customers (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL,
    name VARCHAR(255) NOT NULL,
    phone_number VARCHAR(20) NOT NULL,
    email VARCHAR(255),
    created_at TIMESTAMP NOT NULL,
    last_contact_at TIMESTAMP,
    UNIQUE (tenant_id, phone_number)
);
```

### Integration with Actions

**CreateBookingAction** uses customer repository to:
- Reuse existing customers instead of creating duplicates
- Update customer contact information on each booking
- Track last contact time for CRM purposes

### Example Usage

```java
// In CreateBookingAction
private UUID findOrCreateCustomer(UUID tenantId, String name, String phone, String email) {
    // Try phone lookup
    Optional<Customer> existing = customerRepository
        .findByTenantIdAndPhoneNumber(tenantId, phone);
    
    if (existing.isPresent()) {
        Customer customer = existing.get();
        customer.updateContactInfo(name, email);
        customer.recordContact();
        customerRepository.save(customer);
        return customer.getId();
    }
    
    // Try email lookup if phone not found
    // ... fallback logic ...
    
    // Create new customer
    Customer newCustomer = Customer.create(tenantId, name, phone, email);
    customerRepository.save(newCustomer);
    return newCustomer.getId();
}
```

## Testing

See `CreateBookingActionTest` for unit tests of find-or-create logic.

## Future Enhancements

- Customer loyalty programs
- Contact preferences (SMS, email)
- Customer notes/tags
- Booking history analytics
