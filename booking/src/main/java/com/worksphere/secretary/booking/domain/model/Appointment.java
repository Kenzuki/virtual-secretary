package com.worksphere.secretary.booking.domain.model;

import com.worksphere.secretary.booking.domain.event.*;
import com.worksphere.secretary.booking.infrastructure.security.EncryptedStringConverter;
import com.worksphere.secretary.domain.core.Result;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Aggregate Root for Appointment entity.
 * Encapsulates all business logic related to appointment lifecycle.
 */
@Entity
@Table(name = "appointments")
public class Appointment extends JpaAggregateRoot<UUID> {

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Embedded
    private ServiceType serviceType;

    @Embedded
    private TimeSlot timeSlot;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AppointmentStatus status;

    @Column(name = "calendar_event_id")
    private String calendarEventId;

    @Column(name = "source_call_id")
    private String sourceCallId;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "customer_name")
    private String customerName;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "customer_phone")
    private String customerPhone;

    @Column(name = "customer_phone_index", length = 64)
    private String customerPhoneIndex;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "customer_email")
    private String customerEmail;

    @Column(name = "notes", length = 1000)
    private String notes;

    @Column(name = "cancellation_reason", length = 500)
    private String cancellationReason;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected Appointment() {
        // For JPA
    }

    private Appointment(
            UUID id,
            UUID tenantId,
            UUID customerId,
            ServiceType serviceType,
            TimeSlot timeSlot,
            String customerName,
            String customerPhone,
            String customerPhoneIndex,
            String customerEmail,
            String sourceCallId) {
        super(id);
        this.tenantId = Objects.requireNonNull(tenantId, "TenantId cannot be null");
        this.customerId = Objects.requireNonNull(customerId, "CustomerId cannot be null");
        this.serviceType = Objects.requireNonNull(serviceType, "ServiceType cannot be null");
        this.timeSlot = Objects.requireNonNull(timeSlot, "TimeSlot cannot be null");
        this.status = AppointmentStatus.SCHEDULED;
        this.customerName = customerName;
        this.customerPhone = customerPhone;
        this.customerPhoneIndex = customerPhoneIndex;
        this.customerEmail = customerEmail;
        this.sourceCallId = sourceCallId;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();

        registerEvent(new AppointmentCreated(id, tenantId, customerId, serviceType, timeSlot, customerName, customerPhone));
    }

    public static Appointment create(
            UUID tenantId,
            UUID customerId,
            ServiceType serviceType,
            TimeSlot timeSlot,
            String customerName,
            String customerPhone,
            String customerPhoneIndex,
            String customerEmail,
            String sourceCallId) {
        return new Appointment(
                UUID.randomUUID(),
                tenantId,
                customerId,
                serviceType,
                timeSlot,
                customerName,
                customerPhone,
                customerPhoneIndex,
                customerEmail,
                sourceCallId
        );
    }

    public Result<Appointment> reschedule(TimeSlot newTimeSlot) {
        Objects.requireNonNull(newTimeSlot, "New time slot cannot be null");

        if (status == AppointmentStatus.CANCELLED) {
            return Result.failure("Cannot reschedule a cancelled appointment");
        }

        if (status == AppointmentStatus.COMPLETED) {
            return Result.failure("Cannot reschedule a completed appointment");
        }

        if (status == AppointmentStatus.NO_SHOW) {
            return Result.failure("Cannot reschedule a no-show appointment");
        }

        TimeSlot oldTimeSlot = this.timeSlot;
        this.timeSlot = newTimeSlot;
        this.status = AppointmentStatus.RESCHEDULED;
        this.updatedAt = LocalDateTime.now();

        registerEvent(new AppointmentRescheduled(this.getId(), this.tenantId, this.customerId, this.serviceType, oldTimeSlot, newTimeSlot, this.customerName, this.customerPhone));
        return Result.success(this);
    }

    public Result<Appointment> cancel(String reason) {
        if (status == AppointmentStatus.CANCELLED) {
            return Result.failure("Appointment is already cancelled");
        }

        if (status == AppointmentStatus.COMPLETED) {
            return Result.failure("Cannot cancel a completed appointment");
        }

        if (status == AppointmentStatus.NO_SHOW) {
            return Result.failure("Cannot cancel a no-show appointment");
        }

        this.status = AppointmentStatus.CANCELLED;
        this.cancellationReason = reason;
        this.updatedAt = LocalDateTime.now();

        registerEvent(new AppointmentCancelled(this.getId(), this.tenantId, this.customerId, this.serviceType, this.timeSlot, this.customerName, this.customerPhone, reason));
        return Result.success(this);
    }

    public Result<Appointment> confirm() {
        if (status == AppointmentStatus.CANCELLED) {
            return Result.failure("Cannot confirm a cancelled appointment");
        }

        if (status == AppointmentStatus.COMPLETED) {
            return Result.failure("Cannot confirm a completed appointment");
        }

        if (status == AppointmentStatus.NO_SHOW) {
            return Result.failure("Cannot confirm a no-show appointment");
        }

        this.status = AppointmentStatus.CONFIRMED;
        this.updatedAt = LocalDateTime.now();

        registerEvent(new AppointmentConfirmed(this.getId()));
        return Result.success(this);
    }

    public Result<Appointment> complete() {
        if (status == AppointmentStatus.CANCELLED) {
            return Result.failure("Cannot complete a cancelled appointment");
        }

        if (status == AppointmentStatus.COMPLETED) {
            return Result.failure("Appointment is already completed");
        }

        if (status == AppointmentStatus.NO_SHOW) {
            return Result.failure("Cannot complete a no-show appointment");
        }

        this.status = AppointmentStatus.COMPLETED;
        this.updatedAt = LocalDateTime.now();

        registerEvent(new AppointmentCompleted(this.getId()));
        return Result.success(this);
    }

    public Result<Appointment> markNoShow() {
        if (status == AppointmentStatus.CANCELLED) {
            return Result.failure("Cannot mark a cancelled appointment as no-show");
        }

        if (status == AppointmentStatus.COMPLETED) {
            return Result.failure("Cannot mark a completed appointment as no-show");
        }

        if (status == AppointmentStatus.NO_SHOW) {
            return Result.failure("Appointment is already marked as no-show");
        }

        this.status = AppointmentStatus.NO_SHOW;
        this.updatedAt = LocalDateTime.now();

        return Result.success(this);
    }

    public void setCalendarEventId(String calendarEventId) {
        this.calendarEventId = calendarEventId;
        this.updatedAt = LocalDateTime.now();
    }

    public void updateNotes(String notes) {
        this.notes = notes;
        this.updatedAt = LocalDateTime.now();
    }

    public boolean isPast() {
        return timeSlot.end().isBefore(LocalDateTime.now());
    }

    public boolean isUpcoming() {
        return timeSlot.start().isAfter(LocalDateTime.now());
    }

    public boolean isActive() {
        return status == AppointmentStatus.SCHEDULED ||
                status == AppointmentStatus.CONFIRMED ||
                status == AppointmentStatus.RESCHEDULED;
    }

    // Getters
    public UUID getTenantId() {
        return tenantId;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public ServiceType getServiceType() {
        return serviceType;
    }

    public TimeSlot getTimeSlot() {
        return timeSlot;
    }

    public AppointmentStatus getStatus() {
        return status;
    }

    public String getCalendarEventId() {
        return calendarEventId;
    }

    public String getSourceCallId() {
        return sourceCallId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public String getCustomerPhone() {
        return customerPhone;
    }

    public String getCustomerPhoneIndex() {
        return customerPhoneIndex;
    }

    public String getCustomerEmail() {
        return customerEmail;
    }

    public String getNotes() {
        return notes;
    }

    public String getCancellationReason() {
        return cancellationReason;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

}
