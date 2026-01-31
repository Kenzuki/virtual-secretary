package com.worksphere.secretary.tenant.domain;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.AggregateRoot;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/**
 * Aggregate Root for Tenant Configuration.
 * Represents a tenant's settings and business rules.
 */
@Entity
@Table(name = "tenants")
public class TenantConfiguration extends AggregateRoot<UUID> {

    @Column(name = "company_name", nullable = false)
    private String companyName;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected TenantConfiguration() {
        super();
    }

    public TenantConfiguration(TenantId tenantId, String companyName) {
        super(tenantId.value());
        this.companyName = companyName;
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    public TenantId getTenantId() {
        return TenantId.of(getId());
    }

    public void updateCompanyName(String newCompanyName) {
        this.companyName = newCompanyName;
        this.updatedAt = Instant.now();
    }

    @PrePersist
    protected void onCreate() {
        if (id == null) {
            id = UUID.randomUUID();
        }
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        if (updatedAt == null) {
            updatedAt = Instant.now();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public String getCompanyName() {
        return companyName;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
