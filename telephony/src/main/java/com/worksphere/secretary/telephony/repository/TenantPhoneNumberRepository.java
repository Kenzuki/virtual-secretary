package com.worksphere.secretary.telephony.repository;

import com.worksphere.secretary.telephony.domain.model.TenantPhoneNumber;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for TenantPhoneNumber lookup.
 * <p>
 * The hot path is {@link #findTenantIdByActivePhoneNumber(String)} which is cached
 * with a 30-minute TTL (phone-to-tenant mapping rarely changes).
 */
@Repository
public interface TenantPhoneNumberRepository extends JpaRepository<TenantPhoneNumber, UUID> {

    /**
     * Returns the tenant ID for an active registered phone number.
     * Cached to minimise DB round-trips on every incoming Twilio call.
     * <p>
     * The {@code unless} guard follows the null-safe SpEL pattern established in
     * {@link CallRepository} (Bug #5 in project MEMORY.md): always check
     * {@code #result == null} BEFORE calling methods on the result to avoid
     * {@code SpelEvaluationException} when Spring Data JPA proxies return null.
     *
     * @param phoneNumber the dialed E.164 number
     * @return tenant UUID wrapped in Optional, or empty if unknown / inactive
     */
    @Cacheable(value = "phoneNumbers", key = "#phoneNumber",
               unless = "#result == null || !#result.isPresent()")
    @Query("SELECT p.tenantId FROM TenantPhoneNumber p WHERE p.phoneNumber = :phoneNumber AND p.active = TRUE")
    Optional<UUID> findTenantIdByActivePhoneNumber(@Param("phoneNumber") String phoneNumber);

    @Cacheable(value = "phoneNumbers", key = "'app:' + #applicationSid",
               unless = "#result == null || !#result.isPresent()")
    @Query("SELECT p FROM TenantPhoneNumber p WHERE p.applicationSid = :applicationSid AND p.active = TRUE")
    Optional<TenantPhoneNumber> findActiveByApplicationSid(@Param("applicationSid") String applicationSid);

    /**
     * Lists all phone numbers registered to a given tenant, newest first.
     *
     * @param tenantId the tenant ID
     * @return ordered list of registered numbers
     */
    List<TenantPhoneNumber> findByTenantIdOrderByCreatedAtDesc(UUID tenantId);

    /**
     * Checks whether a phone number is already registered (active or inactive).
     *
     * @param phoneNumber the phone number to check
     * @return true if the number exists in the table
     */
    boolean existsByPhoneNumber(String phoneNumber);
}
