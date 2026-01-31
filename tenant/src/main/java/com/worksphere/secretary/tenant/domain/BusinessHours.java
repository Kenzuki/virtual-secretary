package com.worksphere.secretary.tenant.domain;

import com.worksphere.secretary.domain.core.ValueObject;

import java.time.DayOfWeek;
import java.time.LocalTime;

/**
 * Value Object representing business operating hours for a specific day.
 */
public final class BusinessHours implements ValueObject {
    private final DayOfWeek dayOfWeek;
    private final LocalTime openTime;
    private final LocalTime closeTime;
    private final boolean closed;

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

    public BusinessHours(DayOfWeek dayOfWeek, LocalTime openTime, LocalTime closeTime) {
        this.dayOfWeek = dayOfWeek;
        this.openTime = openTime;
        this.closeTime = closeTime;
        this.closed = false;
    }

    public static BusinessHours closed(DayOfWeek dayOfWeek) {
        return new BusinessHours(dayOfWeek, null, null, true);
    }

    private BusinessHours(DayOfWeek dayOfWeek, LocalTime openTime, LocalTime closeTime, boolean closed) {
        this.dayOfWeek = dayOfWeek;
        this.openTime = openTime;
        this.closeTime = closeTime;
        this.closed = closed;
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
