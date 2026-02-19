package com.worksphere.secretary.tenant.domain;

import com.worksphere.secretary.domain.core.Entity;
import jakarta.persistence.*;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.UUID;

/**
 * Entity representing business operating hours for a specific day.
 */
@jakarta.persistence.Entity
@Table(name = "business_hours")
public class BusinessHours extends Entity<UUID> {

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Enumerated(EnumType.STRING)
    @Column(name = "day_of_week", nullable = false)
    private DayOfWeek dayOfWeek;

    @Column(name = "open_time")
    private LocalTime openTime;

    @Column(name = "close_time")
    private LocalTime closeTime;

    @Column(name = "is_closed", nullable = false)
    private boolean closed;

    protected BusinessHours() {
        super();
    }

    public BusinessHours(UUID tenantId, DayOfWeek dayOfWeek, LocalTime openTime, LocalTime closeTime) {
        super(UUID.randomUUID());
        this.tenantId = tenantId;
        this.dayOfWeek = dayOfWeek;
        this.openTime = openTime;
        this.closeTime = closeTime;
        this.closed = false;
        validateCommon();
        validateHours();
    }

    public static BusinessHours closed(UUID tenantId, DayOfWeek dayOfWeek) {
        return new BusinessHours(tenantId, dayOfWeek, null, null, true);
    }

    private BusinessHours(UUID tenantId, DayOfWeek dayOfWeek, LocalTime openTime, LocalTime closeTime, boolean closed) {
        super(UUID.randomUUID());
        this.tenantId = tenantId;
        this.dayOfWeek = dayOfWeek;
        this.openTime = openTime;
        this.closeTime = closeTime;
        this.closed = closed;
        validateCommon();
    }

    private void validateCommon() {
        if (tenantId == null) {
            throw new IllegalArgumentException("Tenant ID cannot be null");
        }
        if (dayOfWeek == null) {
            throw new IllegalArgumentException("Day of week cannot be null");
        }
    }

    private void validateHours() {
        if (!closed && (openTime == null || closeTime == null)) {
            throw new IllegalArgumentException("Open and close times must be set for non-closed days");
        }
        if (!closed && !closeTime.isAfter(openTime)) {
            throw new IllegalArgumentException("Close time must be after open time");
        }
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public DayOfWeek getDayOfWeek() {
        return dayOfWeek;
    }

    public LocalTime getOpenTime() {
        return openTime;
    }

    public LocalTime getCloseTime() {
        return closeTime;
    }

    public boolean isClosed() {
        return closed;
    }

    public boolean isOpen() {
        return !closed;
    }

    public boolean isWithinHours(LocalTime time) {
        if (closed) {
            return false;
        }
        return !time.isBefore(openTime) && !time.isAfter(closeTime);
    }
}
