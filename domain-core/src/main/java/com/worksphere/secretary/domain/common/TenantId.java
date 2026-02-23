package com.worksphere.secretary.domain.common;

import com.worksphere.secretary.domain.core.ValueObject;
import com.worksphere.secretary.domain.exception.ValidationException;

import java.util.UUID;

/**
 * Value Object representing a Tenant identifier.
 * Immutable and validated.
 */
public record TenantId(UUID value) implements ValueObject {

    public TenantId {
        if (value == null) {
            throw new ValidationException("TenantId cannot be null");
        }
    }

    public static TenantId of(UUID value) {
        return new TenantId(value);
    }

    public static TenantId of(String value) {
        if (value == null) {
            throw new ValidationException("TenantId cannot be null");
        }
        try {
            return new TenantId(UUID.fromString(value));
        } catch (IllegalArgumentException e) {
            throw new ValidationException("Invalid TenantId format: " + value, e);
        }
    }

    public static TenantId generate() {
        return new TenantId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
