package com.worksphere.secretary.domain.core;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/**
 * Base class for Domain Events.
 * Events represent something that happened in the domain.
 */
public abstract class DomainEvent {
    private final UUID eventId;
    private final Instant occurredOn;

    protected DomainEvent() {
        this(Clock.systemUTC());
    }

    protected DomainEvent(Clock clock) {
        this.eventId = UUID.randomUUID();
        this.occurredOn = Instant.now(clock);
    }

    public UUID getEventId() {
        return eventId;
    }

    public Instant getOccurredOn() {
        return occurredOn;
    }
}
