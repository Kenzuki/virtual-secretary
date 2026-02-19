package com.worksphere.secretary.telephony.repository;

import com.worksphere.secretary.telephony.domain.model.TenantPhoneNumber;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class TenantPhoneNumberRepositoryTest {

    @Autowired
    private TenantPhoneNumberRepository repository;

    @Test
    void shouldReturnTenantIdForActiveNumber() {
        // Given
        UUID tenantId = UUID.randomUUID();
        TenantPhoneNumber number = TenantPhoneNumber.register(tenantId, "+48100200300", "Main line");
        repository.save(number);

        // When
        Optional<UUID> found = repository.findTenantIdByActivePhoneNumber("+48100200300");

        // Then
        assertThat(found).isPresent();
        assertThat(found.get()).isEqualTo(tenantId);
    }

    @Test
    void shouldReturnEmptyForUnknownNumber() {
        // When
        Optional<UUID> found = repository.findTenantIdByActivePhoneNumber("+48999888777");

        // Then
        assertThat(found).isEmpty();
    }

    @Test
    void shouldReturnEmptyForInactiveNumber() {
        // Given
        UUID tenantId = UUID.randomUUID();
        TenantPhoneNumber number = TenantPhoneNumber.register(tenantId, "+48111222333", "Inactive");
        number.deactivate();
        repository.save(number);

        // When
        Optional<UUID> found = repository.findTenantIdByActivePhoneNumber("+48111222333");

        // Then
        assertThat(found).isEmpty();
    }

    @Test
    void shouldIsolateTwoTenantsWithSeparateNumbers() {
        // Given
        UUID tenantA = UUID.randomUUID();
        UUID tenantB = UUID.randomUUID();

        TenantPhoneNumber numberA = TenantPhoneNumber.register(tenantA, "+48500600700", "Tenant A");
        TenantPhoneNumber numberB = TenantPhoneNumber.register(tenantB, "+48800900100", "Tenant B");
        repository.saveAll(List.of(numberA, numberB));

        // When
        Optional<UUID> foundA = repository.findTenantIdByActivePhoneNumber("+48500600700");
        Optional<UUID> foundB = repository.findTenantIdByActivePhoneNumber("+48800900100");

        // Then
        assertThat(foundA).isPresent().contains(tenantA);
        assertThat(foundB).isPresent().contains(tenantB);
        assertThat(foundA.get()).isNotEqualTo(foundB.get());
    }

    @Test
    void shouldDetectExistingPhoneNumber() {
        // Given
        UUID tenantId = UUID.randomUUID();
        TenantPhoneNumber number = TenantPhoneNumber.register(tenantId, "+48321654987", "Exists check");
        repository.save(number);

        // When / Then
        assertThat(repository.existsByPhoneNumber("+48321654987")).isTrue();
        assertThat(repository.existsByPhoneNumber("+48000000000")).isFalse();
    }
}
