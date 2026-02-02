package com.worksphere.secretary.booking.application;

import com.worksphere.secretary.booking.domain.model.Appointment;
import com.worksphere.secretary.booking.infrastructure.eventstore.DomainEventStore;
import com.worksphere.secretary.booking.infrastructure.outbox.OutboxPublisher;
import com.worksphere.secretary.booking.repository.AppointmentRepository;
import com.worksphere.secretary.domain.core.DomainEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Application service for Appointment aggregate.
 * Orchestrates persistence, event storage, and outbox publishing.
 */
@Service
public class AppointmentApplicationService {

    private static final Logger logger = LoggerFactory.getLogger(AppointmentApplicationService.class);
    private static final String AGGREGATE_TYPE = "Appointment";

    private final AppointmentRepository appointmentRepository;
    private final DomainEventStore eventStore;
    private final OutboxPublisher outboxPublisher;

    public AppointmentApplicationService(
            AppointmentRepository appointmentRepository,
            DomainEventStore eventStore,
            OutboxPublisher outboxPublisher) {
        this.appointmentRepository = appointmentRepository;
        this.eventStore = eventStore;
        this.outboxPublisher = outboxPublisher;
    }

    /**
     * Save an appointment and publish its domain events.
     * This is the main entry point for persisting appointments with event publishing.
     */
    @Transactional
    public Appointment save(Appointment appointment) {
        // 1. Extract domain events before saving
        List<DomainEvent> events = appointment.getDomainEvents();

        // 2. Save the appointment
        Appointment savedAppointment = appointmentRepository.save(appointment);
        logger.info("Saved appointment: {} for tenant: {}",
                savedAppointment.getId(), savedAppointment.getTenantId());

        // 3. Store events in event store (audit trail)
        if (!events.isEmpty()) {
            eventStore.storeAll(
                    events,
                    AGGREGATE_TYPE,
                    savedAppointment.getId().toString(),
                    savedAppointment.getTenantId().toString()
            );
            logger.debug("Stored {} domain events for appointment: {}", events.size(), savedAppointment.getId());
        }

        // 4. Publish events to outbox (webhooks)
        if (!events.isEmpty()) {
            outboxPublisher.publishAll(
                    events,
                    AGGREGATE_TYPE,
                    savedAppointment.getId().toString(),
                    savedAppointment.getTenantId().toString()
            );
            logger.debug("Published {} events to outbox for appointment: {}", events.size(), savedAppointment.getId());
        }

        // 5. Clear events from aggregate
        appointment.clearDomainEvents();

        return savedAppointment;
    }

    /**
     * Save multiple appointments and publish their events.
     */
    @Transactional
    public List<Appointment> saveAll(List<Appointment> appointments) {
        return appointments.stream()
                .map(this::save)
                .toList();
    }
}
