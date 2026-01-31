package com.worksphere.secretary.tenant.domain;

import com.worksphere.secretary.domain.core.Entity;

import java.util.UUID;

/**
 * Entity representing a service offered by a tenant.
 */
public class ServiceDefinition extends Entity<UUID> {
    private final String name;
    private final String description;
    private final int durationMinutes;
    private final boolean active;

    public ServiceDefinition(UUID id, String name, String description, int durationMinutes, boolean active) {
        super(id);
        this.name = name;
        this.description = description;
        this.durationMinutes = durationMinutes;
        this.active = active;
    }

    public static ServiceDefinition create(String name, String description, int durationMinutes) {
        return new ServiceDefinition(UUID.randomUUID(), name, description, durationMinutes, true);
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

    public boolean isActive() {
        return active;
    }
}
