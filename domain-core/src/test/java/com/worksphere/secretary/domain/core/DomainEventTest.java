package com.worksphere.secretary.domain.core;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class DomainEventTest {

    static class TestDomainEvent extends DomainEvent {
        TestDomainEvent() {
            super();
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
    @DisplayName("should set occurredOn to non-null Instant")
    void shouldSetOccurredOnTimestamp() {
        Instant before = Instant.now();
        TestDomainEvent event = new TestDomainEvent();
        Instant after = Instant.now();

        assertThat(event.getOccurredOn()).isNotNull();
        assertThat(event.getOccurredOn()).isAfterOrEqualTo(before);
        assertThat(event.getOccurredOn()).isBeforeOrEqualTo(after);
    }
}
