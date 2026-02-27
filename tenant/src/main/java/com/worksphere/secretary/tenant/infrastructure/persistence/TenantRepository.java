package com.worksphere.secretary.tenant.infrastructure.persistence;

import com.worksphere.secretary.tenant.domain.TenantConfiguration;
import org.jspecify.annotations.NullMarked;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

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
    @NullMarked
    Optional<TenantConfiguration> findById(UUID id);

    /**
     * Find all tenants with eagerly loaded collections, paginated.
     * Uses @EntityGraph to avoid LazyInitializationException.
     */
    @EntityGraph(attributePaths = {"businessHours", "services"})
    @NullMarked
    Page<TenantConfiguration> findAll(Pageable pageable);
}
