package com.worksphere.secretary.tenant.infrastructure.persistence;

import com.worksphere.secretary.tenant.domain.TenantConfiguration;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for TenantConfiguration persistence.
 */
@Repository
public interface TenantRepository extends JpaRepository<TenantConfiguration, UUID> {

    /**
     * Find tenant by ID with eagerly loaded collections.
     * Uses @EntityGraph to avoid LazyInitializationException.
     */
    @EntityGraph(attributePaths = {"businessHours", "services"})
    Optional<TenantConfiguration> findById(UUID id);

    /**
     * Find all tenants with eagerly loaded collections.
     * Uses @EntityGraph to avoid LazyInitializationException.
     */
    @EntityGraph(attributePaths = {"businessHours", "services"})
    List<TenantConfiguration> findAll();
}
