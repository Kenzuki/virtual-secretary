package com.worksphere.secretary.domain.core;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class DomainEventTest {

    static class TestDomainEvent extends DomainEvent {
        TestDomainEvent() {
            super();
        }

        TestDomainEvent(Clock clock) {
            super(clock);
        }
    }

    @Test
    @DisplayName("should auto-generate non-null eventId")
    void shouldAutoGenerateEventId() {
        TestDomainEvent event = new TestDomainEvent();

        assertThat(event.getEventId()).isNotNull();
    }

    @Test
    @DisplayName("should generate unique eventIds for each event")
    void shouldGenerateUniqueEventIds() {
        TestDomainEvent event1 = new TestDomainEvent();
        TestDomainEvent event2 = new TestDomainEvent();

        assertThat(event1.getEventId()).isNotEqualTo(event2.getEventId());
    }

    @Test
    @DisplayName("should set occurredOn to the time provided by the clock")
    void shouldSetOccurredOnTimestamp() {
        Instant fixedInstant = Instant.parse("2026-02-24T10:00:00Z");
        Clock fixedClock = Clock.fixed(fixedInstant, ZoneOffset.UTC);

        TestDomainEvent event = new TestDomainEvent(fixedClock);

        assertThat(event.getOccurredOn()).isEqualTo(fixedInstant);
    }
}
