package com.worksphere.secretary.integration.infrastructure.persistence;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.integration.domain.CalendarProvider;
import com.worksphere.secretary.integration.domain.OAuthToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repository for managing OAuth tokens.
 */
@Repository
public interface OAuthTokenRepository extends JpaRepository<OAuthToken, Long> {

    /**
     * Finds an OAuth token for a specific tenant and provider.
     */
    @Query("SELECT t FROM OAuthToken t WHERE t.tenantId = :tenantId AND t.provider = :provider")
    Optional<OAuthToken> findByTenantIdAndProvider(
        @Param("tenantId") TenantId tenantId,
        @Param("provider") CalendarProvider provider
    );

    /**
     * Checks if a tenant has an active token for a provider.
     */
    default boolean existsForTenant(TenantId tenantId, CalendarProvider provider) {
        return findByTenantIdAndProvider(tenantId, provider).isPresent();
    }

    /**
     * Deletes all tokens for a specific tenant and provider.
     */
    void deleteByTenantIdAndProvider(TenantId tenantId, CalendarProvider provider);
}
