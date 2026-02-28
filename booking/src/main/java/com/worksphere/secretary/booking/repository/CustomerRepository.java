package com.worksphere.secretary.booking.repository;

import com.worksphere.secretary.booking.domain.model.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for Customer aggregate root.
 * Provides data access methods with multi-tenancy support.
 */
@Repository
public interface CustomerRepository extends JpaRepository<Customer, UUID> {

    /**
     * Find customer by phone number blind index and tenant ID for tenant isolation.
     *
     * @param tenantId         Tenant ID
     * @param phoneNumberIndex HMAC-SHA256 blind index of the phone number
     * @return Optional containing customer if found
     */
    Optional<Customer> findByTenantIdAndPhoneNumberIndex(UUID tenantId, String phoneNumberIndex);

    /**
     * Find customer by email blind index and tenant ID for tenant isolation.
     *
     * @param tenantId   Tenant ID
     * @param emailIndex HMAC-SHA256 blind index of the email
     * @return Optional containing customer if found
     */
    Optional<Customer> findByTenantIdAndEmailIndex(UUID tenantId, String emailIndex);

    /**
     * Find all customers for a specific tenant.
     *
     * @param tenantId Tenant ID
     * @return List of customers
     */
    List<Customer> findByTenantId(UUID tenantId);

    /**
     * Count total customers for a tenant.
     *
     * @param tenantId Tenant ID
     * @return Customer count
     */
    long countByTenantId(UUID tenantId);
}
