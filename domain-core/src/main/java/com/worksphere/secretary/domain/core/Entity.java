package com.worksphere.secretary.domain.core;

import java.util.Objects;

/**
 * Base class for DDD entities.
 * Entities have identity and lifecycle.
 */
public abstract class Entity<ID> {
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
        if (o == null) return false;
        Class<?> thisClass = this.getClass();
        Class<?> oClass = o.getClass();
        if (!thisClass.isAssignableFrom(oClass) && !oClass.isAssignableFrom(thisClass)) return false;
        if (getId() == null) return false;
        Entity<?> entity = (Entity<?>) o;
        return getId().equals(entity.getId());
    }

    @Override
    public int hashCode() {
        return Objects.hash(getId());
    }
}
