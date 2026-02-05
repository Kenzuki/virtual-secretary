package com.worksphere.secretary.tenant.infrastructure.persistence;

import com.worksphere.secretary.tenant.domain.ServiceDefinition;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for ServiceDefinition persistence.
 */
@Repository
public interface ServiceRepository extends JpaRepository<ServiceDefinition, UUID> {

    /**
     * Find service by tenant ID and name.
     *
     * @param tenantId Tenant ID
     * @param name Service name
     * @return Optional containing service if found
     */
    Optional<ServiceDefinition> findByTenantIdAndName(UUID tenantId, String name);

    /**
     * Find all services for a specific tenant.
     *
     * @param tenantId Tenant ID
     * @return List of services
     */
    List<ServiceDefinition> findByTenantId(UUID tenantId);

    /**
     * Find all active services for a specific tenant.
     *
     * @param tenantId Tenant ID
     * @param active Active status
     * @return List of active services
     */
    List<ServiceDefinition> findByTenantIdAndActive(UUID tenantId, boolean active);

    /**
     * Check if a service with the given name exists for a tenant.
     *
     * @param tenantId Tenant ID
     * @param name Service name
     * @return True if exists, false otherwise
     */
    boolean existsByTenantIdAndName(UUID tenantId, String name);
}
