package com.worksphere.secretary.booking.domain.model;

import com.worksphere.secretary.booking.infrastructure.security.EncryptedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Aggregate Root for Customer entity.
 * Represents a customer who can book appointments.
 * <p>
 * Customers are identified by phone number (primary) or email (secondary).
 * Multiple bookings by the same phone/email will reuse the same Customer.
 */
@Entity
@Table(name = "customers")
public class Customer extends JpaAggregateRoot<UUID> {

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "name", nullable = false)
    private String name;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "phone_number", nullable = false)
    private String phoneNumber;

    @Column(name = "phone_number_index", length = 64)
    private String phoneNumberIndex;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "email")
    private String email;

    @Column(name = "email_index", length = 64)
    private String emailIndex;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "last_contact_at", nullable = false)
    private LocalDateTime lastContactAt;

    protected Customer() {
        // For JPA
    }

    private Customer(
            UUID id,
            UUID tenantId,
            String name,
            String phoneNumber,
            String phoneNumberIndex,
            String email,
            String emailIndex) {
        super(id);
        this.tenantId = Objects.requireNonNull(tenantId, "TenantId cannot be null");
        this.name = Objects.requireNonNull(name, "Name cannot be null");
        this.phoneNumber = Objects.requireNonNull(phoneNumber, "Phone number cannot be null");
        this.phoneNumberIndex = phoneNumberIndex;
        this.email = email;
        this.emailIndex = emailIndex;
        this.createdAt = LocalDateTime.now();
        this.lastContactAt = LocalDateTime.now();
    }

    /**
     * Creates a new Customer.
     *
     * @param tenantId    Tenant ID
     * @param name        Customer name
     * @param phoneNumber Customer phone number (must be unique)
     * @param email       Customer email (optional)
     * @return New Customer instance
     */
    public static Customer create(
            UUID tenantId,
            String name,
            String phoneNumber,
            String phoneNumberIndex,
            String email,
            String emailIndex) {
        return new Customer(
                UUID.randomUUID(),
                tenantId,
                name,
                phoneNumber,
                phoneNumberIndex,
                email,
                emailIndex
        );
    }

    /**
     * Updates customer contact information.
     * Name and email can be updated, phone number is immutable.
     *
     * @param newName  New name (optional, if null keeps current)
     * @param newEmail New email (optional, if null keeps current)
     */
    public void updateContactInfo(String newName, String newEmail, String newEmailIndex) {
        if (newName != null && !newName.isBlank()) {
            this.name = newName;
        }
        if (newEmail != null && !newEmail.isBlank()) {
            this.email = newEmail;
            this.emailIndex = newEmailIndex;
        }
    }

    /**
     * Enriches contact info with provided values, only filling in fields
     * that are currently null or blank. Existing data is never overwritten.
     * Use this when the caller's identity is not verified against the target profile.
     *
     * @param name  Name to set only if currently blank
     * @param email Email to set only if currently blank
     */
    public void enrichContactInfo(String name, String email, String emailIndex) {
        if ((this.name == null || this.name.isBlank()) && name != null && !name.isBlank()) {
            this.name = name;
        }
        if ((this.email == null || this.email.isBlank()) && email != null && !email.isBlank()) {
            this.email = email;
            this.emailIndex = emailIndex;
        }
    }

    /**
     * Records a new contact event with this customer.
     * Updates the lastContactAt timestamp.
     */
    public void recordContact() {
        this.lastContactAt = LocalDateTime.now();
    }

    // Getters
    public UUID getTenantId() {
        return tenantId;
    }

    public String getName() {
        return name;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public String getEmail() {
        return email;
    }

    public String getPhoneNumberIndex() {
        return phoneNumberIndex;
    }

    public String getEmailIndex() {
        return emailIndex;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getLastContactAt() {
        return lastContactAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Customer customer = (Customer) o;
        return Objects.equals(getId(), customer.getId());
    }

    @Override
    public String toString() {
        return "Customer{id=" + getId() + ", tenantId=" + tenantId + "}";
    }
}
