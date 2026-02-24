package com.worksphere.secretary.domain.core;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AggregateRootTest {

    static class TestEvent extends DomainEvent {
        private final String data;

        TestEvent(String data) {
            super();
            this.data = data;
        }

        String getData() {
            return data;
        }
    }

    static class TestAggregate extends AggregateRoot<UUID> {
        TestAggregate(UUID id) {
            super(id);
        }

        void publishEvent(DomainEvent event) {
            registerEvent(event);
        }
    }

    @Test
    @DisplayName("should start with no domain events")
    void shouldStartWithNoDomainEvents() {
        TestAggregate aggregate = new TestAggregate(UUID.randomUUID());

        assertThat(aggregate.getDomainEvents()).isEmpty();
    }

    @Test
    @DisplayName("should register domain events")
    void shouldRegisterDomainEvents() {
        TestAggregate aggregate = new TestAggregate(UUID.randomUUID());
        TestEvent event = new TestEvent("test-data");

        aggregate.publishEvent(event);

        assertThat(aggregate.getDomainEvents()).hasSize(1);
        assertThat(aggregate.getDomainEvents().getFirst()).isInstanceOf(TestEvent.class);
        assertThat(((TestEvent) aggregate.getDomainEvents().getFirst()).getData()).isEqualTo("test-data");
    }

    @Test
    @DisplayName("should accumulate multiple events")
    void shouldAccumulateMultipleEvents() {
        TestAggregate aggregate = new TestAggregate(UUID.randomUUID());

        aggregate.publishEvent(new TestEvent("event-1"));
        aggregate.publishEvent(new TestEvent("event-2"));
        aggregate.publishEvent(new TestEvent("event-3"));

        assertThat(aggregate.getDomainEvents()).hasSize(3);
    }

    @Test
    @DisplayName("should return unmodifiable events list")
    void shouldReturnUnmodifiableEventsList() {
        TestAggregate aggregate = new TestAggregate(UUID.randomUUID());
        aggregate.publishEvent(new TestEvent("event"));

        List<DomainEvent> events = aggregate.getDomainEvents();

        assertThatThrownBy(() -> events.add(new TestEvent("extra")))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("should clear domain events")
    void shouldClearDomainEvents() {
        TestAggregate aggregate = new TestAggregate(UUID.randomUUID());
        aggregate.publishEvent(new TestEvent("event-1"));
        aggregate.publishEvent(new TestEvent("event-2"));

        aggregate.clearDomainEvents();

        assertThat(aggregate.getDomainEvents()).isEmpty();
    }

    @Test
    @DisplayName("should handle concurrent event registration without losing writes")
    void shouldHandleConcurrentEventRegistration() throws InterruptedException {
        TestAggregate aggregate = new TestAggregate(UUID.randomUUID());
        int threadCount = 10;
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadCount);

        try (ExecutorService executor = Executors.newFixedThreadPool(threadCount)) {
            for (int i = 0; i < threadCount; i++) {
                int idx = i;
                executor.submit(() -> {
                    try {
                        startLatch.await();
                        aggregate.publishEvent(new TestEvent("event-" + idx));
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    } finally {
                        doneLatch.countDown();
                    }
                });
            }

            startLatch.countDown();
            doneLatch.await();

            assertThat(aggregate.getDomainEvents()).hasSize(threadCount);
        }
    }
}
