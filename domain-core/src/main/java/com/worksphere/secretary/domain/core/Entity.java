package com.worksphere.secretary.domain.core;

import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;

import java.util.Objects;

/**
 * Base class for DDD entities.
 * Entities have identity and lifecycle.
 */
@MappedSuperclass
public abstract class Entity<ID> {
    @Id
    private final ID id;

    protected Entity() {
        this.id = null;
    }

    protected Entity(ID id) {
        this.id = id;
    }

    public ID getId() {
        return id;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Entity<?> entity = (Entity<?>) o;
        return Objects.equals(id, entity.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
