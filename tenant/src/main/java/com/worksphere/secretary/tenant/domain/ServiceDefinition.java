package com.worksphere.secretary.tenant.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Entity representing a service offered by a tenant.
 */
@jakarta.persistence.Entity
@Table(
    name = "services",
    uniqueConstraints = @UniqueConstraint(
        name = "uq_services_tenant_id_name",
        columnNames = {"tenant_id", "name"}
    )
)
public class ServiceDefinition extends JpaEntity<UUID> {

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "description")
    private String description;

    @Column(name = "duration_minutes", nullable = false)
    private int durationMinutes;

    @Column(name = "price", precision = 10, scale = 2)
    private BigDecimal price;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    protected ServiceDefinition() {
        super();
    }

    public ServiceDefinition(UUID tenantId, String name, String description, int durationMinutes, BigDecimal price, boolean active) {
        super(UUID.randomUUID());
        this.tenantId = tenantId;
        this.name = name;
        this.description = description;
        this.durationMinutes = durationMinutes;
        this.price = price;
        this.active = active;
        validateService();
    }

    public static ServiceDefinition create(UUID tenantId, String name, String description, int durationMinutes) {
        return new ServiceDefinition(tenantId, name, description, durationMinutes, null, true);
    }

    public static ServiceDefinition create(UUID tenantId, String name, String description, int durationMinutes, BigDecimal price) {
        return new ServiceDefinition(tenantId, name, description, durationMinutes, price, true);
    }

    private void validateService() {
        if (tenantId == null) {
            throw new IllegalArgumentException("Tenant ID cannot be null");
        }
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Service name cannot be empty");
        }
        if (name.trim().length() < 2) {
            throw new IllegalArgumentException("Service name must be at least 2 characters");
        }
        if (name.length() > 200) {
            throw new IllegalArgumentException("Service name must not exceed 200 characters");
        }
        if (description != null && description.length() > 1000) {
            throw new IllegalArgumentException("Service description must not exceed 1000 characters");
        }
        if (durationMinutes <= 0) {
            throw new IllegalArgumentException("Duration must be positive");
        }
        if (price != null && price.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Price cannot be negative");
        }
    }

    public void deactivate() {
        this.active = false;
    }

    public void activate() {
        this.active = true;
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public int getDurationMinutes() {
        return durationMinutes;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public boolean isActive() {
        return active;
    }
}
