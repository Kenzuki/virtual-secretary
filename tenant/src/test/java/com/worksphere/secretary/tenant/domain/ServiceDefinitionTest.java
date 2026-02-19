package com.worksphere.secretary.tenant.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ServiceDefinitionTest {

    private static final UUID TENANT_ID = UUID.randomUUID();

    @Test
    @DisplayName("should create ServiceDefinition without price")
    void shouldCreateWithoutPrice() {
        ServiceDefinition service = ServiceDefinition.create(
                TENANT_ID, "Haircut", "Basic haircut", 30
        );

        assertThat(service.getId()).isNotNull();
        assertThat(service.getTenantId()).isEqualTo(TENANT_ID);
        assertThat(service.getName()).isEqualTo("Haircut");
        assertThat(service.getDescription()).isEqualTo("Basic haircut");
        assertThat(service.getDurationMinutes()).isEqualTo(30);
        assertThat(service.getPrice()).isNull();
        assertThat(service.isActive()).isTrue();
    }

    @Test
    @DisplayName("should create ServiceDefinition with price")
    void shouldCreateWithPrice() {
        ServiceDefinition service = ServiceDefinition.create(
                TENANT_ID, "Massage", "Relaxing massage", 60, new BigDecimal("50.00")
        );

        assertThat(service.getPrice()).isEqualByComparingTo(new BigDecimal("50.00"));
        assertThat(service.isActive()).isTrue();
    }

    @Test
    @DisplayName("should throw for empty name")
    void shouldThrowForEmptyName() {
        assertThatThrownBy(() -> ServiceDefinition.create(TENANT_ID, "", "desc", 30))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Service name cannot be empty");
    }

    @Test
    @DisplayName("should throw for null name")
    void shouldThrowForNullName() {
        assertThatThrownBy(() -> ServiceDefinition.create(TENANT_ID, null, "desc", 30))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Service name cannot be empty");
    }

    @Test
    @DisplayName("should throw for zero duration")
    void shouldThrowForZeroDuration() {
        assertThatThrownBy(() -> ServiceDefinition.create(TENANT_ID, "Haircut", "desc", 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Duration must be positive");
    }

    @Test
    @DisplayName("should throw for negative duration")
    void shouldThrowForNegativeDuration() {
        assertThatThrownBy(() -> ServiceDefinition.create(TENANT_ID, "Haircut", "desc", -10))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Duration must be positive");
    }

    @Test
    @DisplayName("should throw for negative price")
    void shouldThrowForNegativePrice() {
        assertThatThrownBy(() -> ServiceDefinition.create(
                TENANT_ID, "Haircut", "desc", 30, new BigDecimal("-10.00")
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Price cannot be negative");
    }

    @Test
    @DisplayName("should throw for null tenant ID")
    void shouldThrowForNullTenantId() {
        assertThatThrownBy(() -> ServiceDefinition.create(null, "Haircut", "desc", 30))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Tenant ID cannot be null");
    }

    @Test
    @DisplayName("should throw for too short name")
    void shouldThrowForTooShortName() {
        assertThatThrownBy(() -> ServiceDefinition.create(TENANT_ID, "H", "desc", 30))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Service name must be at least 2 characters");
    }

    @Test
    @DisplayName("should throw for too long name")
    void shouldThrowForTooLongName() {
        String longName = "A".repeat(201);
        assertThatThrownBy(() -> ServiceDefinition.create(TENANT_ID, longName, "desc", 30))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Service name must not exceed 200 characters");
    }

    @Test
    @DisplayName("should throw for too long description")
    void shouldThrowForTooLongDescription() {
        String longDesc = "A".repeat(1001);
        assertThatThrownBy(() -> ServiceDefinition.create(TENANT_ID, "Haircut", longDesc, 30))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Service description must not exceed 1000 characters");
    }

    @Test
    @DisplayName("should deactivate service")
    void shouldDeactivateService() {
        ServiceDefinition service = ServiceDefinition.create(TENANT_ID, "Haircut", "desc", 30);

        service.deactivate();

        assertThat(service.isActive()).isFalse();
    }

    @Test
    @DisplayName("should activate service")
    void shouldActivateService() {
        ServiceDefinition service = ServiceDefinition.create(TENANT_ID, "Haircut", "desc", 30);
        service.deactivate();

        service.activate();

        assertThat(service.isActive()).isTrue();
    }
}
