package com.worksphere.secretary.tenant.application;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.tenant.domain.TenantConfiguration;
import com.worksphere.secretary.tenant.infrastructure.persistence.TenantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Application service for tenant operations.
 */
@Service
public class TenantService {
    private final TenantRepository tenantRepository;

    public TenantService(TenantRepository tenantRepository) {
        this.tenantRepository = tenantRepository;
    }

    @Transactional
    public Result<TenantConfiguration> createTenant(String companyName) {
        TenantId tenantId = TenantId.generate();
        TenantConfiguration tenant = new TenantConfiguration(tenantId, companyName);
        tenantRepository.save(tenant);
        return Result.success(tenant);
    }

    @Transactional(readOnly = true)
    public Optional<TenantConfiguration> findById(TenantId tenantId) {
        return tenantRepository.findById(tenantId.value());
    }

    @Transactional
    public Result<TenantConfiguration> updateCompanyName(TenantId tenantId, String newCompanyName) {
        Optional<TenantConfiguration> tenantOpt = tenantRepository.findById(tenantId.value());

        if (tenantOpt.isEmpty()) {
            return Result.failure("Tenant not found: " + tenantId);
        }

        TenantConfiguration tenant = tenantOpt.get();
        tenant.updateCompanyName(newCompanyName);
        tenantRepository.save(tenant);

        return Result.success(tenant);
    }
}
