package com.worksphere.secretary.domain.core;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class EntityTest {

    // Concrete subclass for testing
    static class TestEntity extends Entity<UUID> {
        TestEntity(UUID id) {
            super(id);
        }
    }

    static class OtherEntity extends Entity<UUID> {
        OtherEntity(UUID id) {
            super(id);
        }
    }

    static class TestTransientEntity extends Entity<UUID> {
        TestTransientEntity() {
            super();
        }
    }

    @Test
    @DisplayName("should be equal when IDs are the same")
    void shouldBeEqualWhenIdsAreSame() {
        UUID id = UUID.randomUUID();
        TestEntity entity1 = new TestEntity(id);
        TestEntity entity2 = new TestEntity(id);

        assertThat(entity1).isEqualTo(entity2);
        assertThat(entity1.hashCode()).isEqualTo(entity2.hashCode());
    }

    @Test
    @DisplayName("should not be equal when IDs differ")
    void shouldNotBeEqualWhenIdsDiffer() {
        TestEntity entity1 = new TestEntity(UUID.randomUUID());
        TestEntity entity2 = new TestEntity(UUID.randomUUID());

        assertThat(entity1).isNotEqualTo(entity2);
    }

    @Test
    @DisplayName("should not be equal to entity of different type")
    void shouldNotBeEqualToDifferentEntityType() {
        UUID id = UUID.randomUUID();
        TestEntity entity1 = new TestEntity(id);
        OtherEntity entity2 = new OtherEntity(id);

        assertThat(entity1).isNotEqualTo(entity2);
    }

    @Test
    @DisplayName("should be equal to itself")
    void shouldBeEqualToItself() {
        TestEntity entity = new TestEntity(UUID.randomUUID());

        assertThat(entity).isEqualTo(entity);
    }

    @Test
    @DisplayName("should not be equal to null")
    void shouldNotBeEqualToNull() {
        TestEntity entity = new TestEntity(UUID.randomUUID());

        assertThat(entity).isNotEqualTo(null);
    }

    @Test
    @DisplayName("should expose ID via getter")
    void shouldExposeIdViaGetter() {
        UUID id = UUID.randomUUID();
        TestEntity entity = new TestEntity(id);

        assertThat(entity.getId()).isEqualTo(id);
    }

    @Test
    @DisplayName("should be equal to a subclass (proxy simulation) with same ID")
    void shouldBeEqualToSubclassWithSameId() {
        UUID id = UUID.randomUUID();
        TestEntity realEntity = new TestEntity(id);
        // Anonymous subclass simulates a Hibernate proxy (which extends the concrete entity)
        TestEntity proxyLike = new TestEntity(id) {};

        assertThat(realEntity).isEqualTo(proxyLike);
        assertThat(proxyLike).isEqualTo(realEntity);
        assertThat(realEntity.hashCode()).isEqualTo(proxyLike.hashCode());
    }

    @Test
    @DisplayName("should not be equal to another entity when both IDs are null")
    void shouldNotBeEqualWhenBothIdsAreNull() {
        TestTransientEntity entity1 = new TestTransientEntity();
        TestTransientEntity entity2 = new TestTransientEntity();

        assertThat(entity1).isNotEqualTo(entity2);
    }

    @Test
    @DisplayName("transient entity (null ID) should be equal only to itself")
    void transientEntityShouldEqualOnlyItself() {
        TestTransientEntity entity = new TestTransientEntity();

        assertThat(entity).isEqualTo(entity);
        assertThat(entity).isNotEqualTo(new TestTransientEntity());
    }
}
