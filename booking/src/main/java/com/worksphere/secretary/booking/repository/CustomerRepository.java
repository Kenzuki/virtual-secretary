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
     * Find customer by phone number and tenant ID for tenant isolation.
     *
     * @param tenantId    Tenant ID
     * @param phoneNumber Customer phone number
     * @return Optional containing customer if found
     */
    Optional<Customer> findByTenantIdAndPhoneNumber(UUID tenantId, String phoneNumber);

    /**
     * Find customer by email and tenant ID for tenant isolation.
     *
     * @param tenantId Tenant ID
     * @param email    Customer email
     * @return Optional containing customer if found
     */
    Optional<Customer> findByTenantIdAndEmail(UUID tenantId, String email);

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
