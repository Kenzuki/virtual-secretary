package com.worksphere.secretary.tenant.infrastructure.persistence;

import com.worksphere.secretary.tenant.domain.ServiceDefinition;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@ActiveProfiles("test")
class ServiceRepositoryTest {

    @Autowired
    private ServiceRepository repository;

    @Test
    @DisplayName("should reject duplicate (tenant_id, name) at DB level")
    void shouldRejectDuplicateNameForSameTenant() {
        UUID tenantId = UUID.randomUUID();

        repository.saveAndFlush(ServiceDefinition.create(tenantId, "Haircut", "Basic haircut", 30));

        assertThatThrownBy(() ->
                repository.saveAndFlush(ServiceDefinition.create(tenantId, "Haircut", "Another haircut", 45))
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("should allow same name for different tenants")
    void shouldAllowSameNameForDifferentTenants() {
        UUID tenantA = UUID.randomUUID();
        UUID tenantB = UUID.randomUUID();

        ServiceDefinition a = repository.saveAndFlush(ServiceDefinition.create(tenantA, "Haircut", "desc", 30));
        ServiceDefinition b = repository.saveAndFlush(ServiceDefinition.create(tenantB, "Haircut", "desc", 30));

        assertThat(a.getId()).isNotEqualTo(b.getId());
        assertThat(repository.findAll()).hasSize(2);
    }
}
