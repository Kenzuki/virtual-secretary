package com.worksphere.secretary.tenant.infrastructure.persistence;

import com.worksphere.secretary.tenant.domain.TenantConfiguration;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

/**
 * Repository for TenantConfiguration persistence.
 */
@Repository
public interface TenantRepository extends JpaRepository<TenantConfiguration, UUID> {
}
