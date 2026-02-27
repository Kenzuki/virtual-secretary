package com.worksphere.secretary.tenant.application;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.tenant.domain.*;
import com.worksphere.secretary.tenant.infrastructure.persistence.TenantRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Optional;
import java.util.UUID;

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

    @Transactional(readOnly = true)
    public Page<TenantConfiguration> findAll(Pageable pageable) {
        return tenantRepository.findAll(pageable);
    }

    @Transactional(readOnly = true)
    public Optional<ServiceDefinition> findServiceById(TenantId tenantId, UUID serviceId) {
        Optional<TenantConfiguration> tenantOpt = tenantRepository.findById(tenantId.value());
        return tenantOpt.flatMap(tenantConfiguration -> tenantConfiguration.getServices()
                .stream()
                .filter(s -> s.getId().equals(serviceId))
                .findFirst());
    }

    @Transactional
    public Result<TenantConfiguration> updateTenant(TenantId tenantId, TenantConfiguration updates) {
        Optional<TenantConfiguration> tenantOpt = tenantRepository.findById(tenantId.value());

        if (tenantOpt.isEmpty()) {
            return Result.failure("Tenant not found: " + tenantId);
        }

        TenantConfiguration tenant = tenantOpt.get();

        if (updates.getCompanyName() != null) {
            tenant.updateCompanyName(updates.getCompanyName());
        }
        if (updates.getGreetingMessage() != null) {
            tenant.setGreetingMessage(updates.getGreetingMessage());
        }
        if (updates.getVoiceId() != null) {
            tenant.setVoiceId(updates.getVoiceId());
        }
        if (updates.getCustomSystemPrompt() != null) {
            tenant.setCustomSystemPrompt(updates.getCustomSystemPrompt());
        }
        if (updates.getCalendarConfig() != null) {
            tenant.setCalendarConfig(updates.getCalendarConfig());
        }
        if (updates.getEscalationPolicy() != null) {
            tenant.setEscalationPolicy(updates.getEscalationPolicy());
        }
        if (updates.getPlan() != null) {
            tenant.setPlan(updates.getPlan());
        }

        tenantRepository.save(tenant);
        return Result.success(tenant);
    }

    @Transactional
    public Result<TenantConfiguration> setBusinessHours(TenantId tenantId, DayOfWeek day, LocalTime openTime, LocalTime closeTime) {
        Optional<TenantConfiguration> tenantOpt = tenantRepository.findById(tenantId.value());

        if (tenantOpt.isEmpty()) {
            return Result.failure("Tenant not found: " + tenantId);
        }

        TenantConfiguration tenant = tenantOpt.get();

        BusinessHours hours = new BusinessHours(tenantId.value(), day, openTime, closeTime);
        tenant.setBusinessHours(day, hours);
        tenantRepository.save(tenant);
        return Result.success(tenant);
    }

    @Transactional
    public Result<TenantConfiguration> setBusinessHoursClosed(TenantId tenantId, DayOfWeek day) {
        Optional<TenantConfiguration> tenantOpt = tenantRepository.findById(tenantId.value());

        if (tenantOpt.isEmpty()) {
            return Result.failure("Tenant not found: " + tenantId);
        }

        TenantConfiguration tenant = tenantOpt.get();

        BusinessHours hours = BusinessHours.closed(tenantId.value(), day);
        tenant.setBusinessHours(day, hours);
        tenantRepository.save(tenant);
        return Result.success(tenant);
    }

    @Transactional
    public Result<TenantConfiguration> addService(TenantId tenantId, ServiceDefinition service) {
        Optional<TenantConfiguration> tenantOpt = tenantRepository.findById(tenantId.value());

        if (tenantOpt.isEmpty()) {
            return Result.failure("Tenant not found: " + tenantId);
        }

        TenantConfiguration tenant = tenantOpt.get();

        tenant.addService(service);
        tenantRepository.save(tenant);
        return Result.success(tenant);
    }

    @Transactional
    public Result<TenantConfiguration> removeService(TenantId tenantId, UUID serviceId) {
        Optional<TenantConfiguration> tenantOpt = tenantRepository.findById(tenantId.value());

        if (tenantOpt.isEmpty()) {
            return Result.failure("Tenant not found: " + tenantId);
        }

        TenantConfiguration tenant = tenantOpt.get();

        tenant.removeService(serviceId);
        tenantRepository.save(tenant);
        return Result.success(tenant);
    }

    @Transactional
    public Result<TenantConfiguration> addFaqEntry(TenantId tenantId, String question, String answer) {
        Optional<TenantConfiguration> tenantOpt = tenantRepository.findById(tenantId.value());

        if (tenantOpt.isEmpty()) {
            return Result.failure("Tenant not found: " + tenantId);
        }

        TenantConfiguration tenant = tenantOpt.get();
        tenant.addFaqEntry(question, answer);
        tenantRepository.save(tenant);
        return Result.success(tenant);
    }

    @Transactional
    public Result<TenantConfiguration> removeFaqEntry(TenantId tenantId, String question) {
        Optional<TenantConfiguration> tenantOpt = tenantRepository.findById(tenantId.value());

        if (tenantOpt.isEmpty()) {
            return Result.failure("Tenant not found: " + tenantId);
        }

        TenantConfiguration tenant = tenantOpt.get();
        tenant.removeFaqEntry(question);
        tenantRepository.save(tenant);
        return Result.success(tenant);
    }

    @Transactional
    public Result<Void> deleteTenant(TenantId tenantId) {
        if (!tenantRepository.existsById(tenantId.value())) {
            return Result.failure("Tenant not found: " + tenantId);
        }

        tenantRepository.deleteById(tenantId.value());
        return Result.success(null);
    }
}
