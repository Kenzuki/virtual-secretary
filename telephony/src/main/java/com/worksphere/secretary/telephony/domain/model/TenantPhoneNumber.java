package com.worksphere.secretary.telephony.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Entity representing a phone number registered to a tenant.
 * <p>
 * Used to route incoming Twilio calls to the correct tenant based on the dialed number.
 * Enforces one-tenant-per-number at the domain level (unique constraint also in DB).
 */
@jakarta.persistence.Entity
@Table(name = "tenant_phone_numbers")
public class TenantPhoneNumber extends JpaEntity<UUID> {

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "phone_number", nullable = false, length = 20)
    private String phoneNumber;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @Column(name = "label", length = 100)
    private String label;

    @Column(name = "application_sid", length = 34)
    private String applicationSid;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    /**
     * JPA constructor.
     */
    protected TenantPhoneNumber() {
        super();
    }

    private TenantPhoneNumber(UUID tenantId, String phoneNumber, String label) {
        super(UUID.randomUUID());
        this.tenantId = Objects.requireNonNull(tenantId, "Tenant ID cannot be null");
        this.phoneNumber = Objects.requireNonNull(phoneNumber, "Phone number cannot be null");
        this.label = label;
        this.active = true;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Factory method to register a phone number for a tenant.
     *
     * @param tenantId    the tenant that owns this number
     * @param phoneNumber the E.164 phone number (e.g. "+48123456789")
     * @param label       optional human-readable label
     * @return a new TenantPhoneNumber instance
     */
    public static TenantPhoneNumber register(UUID tenantId, String phoneNumber, String label) {
        return new TenantPhoneNumber(tenantId, phoneNumber, label);
    }

    /**
     * Activates this phone number so it accepts incoming calls.
     */
    public void activate() {
        this.active = true;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Deactivates this phone number so it no longer routes calls.
     */
    public void deactivate() {
        this.active = false;
        this.updatedAt = LocalDateTime.now();
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public boolean isActive() {
        return active;
    }

    public String getLabel() {
        return label;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public String getApplicationSid() {
        return applicationSid;
    }

    public void linkApplicationSid(String applicationSid) {
        this.applicationSid = applicationSid;
        this.updatedAt = LocalDateTime.now();
    }
}
