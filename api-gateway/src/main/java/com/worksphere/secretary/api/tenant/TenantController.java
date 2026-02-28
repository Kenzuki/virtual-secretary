package com.worksphere.secretary.api.tenant;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.infrastructure.security.ApiKeyPrincipal;
import com.worksphere.secretary.tenant.api.dto.*;
import com.worksphere.secretary.tenant.api.mapper.TenantMapper;
import com.worksphere.secretary.tenant.application.TenantService;
import com.worksphere.secretary.tenant.domain.ServiceDefinition;
import com.worksphere.secretary.tenant.domain.TenantConfiguration;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * REST controller for tenant configuration management.
 */
@RestController
@RequestMapping("/api/tenants")
public class TenantController {

    private static final Logger log = LoggerFactory.getLogger(TenantController.class);

    private final TenantService tenantService;
    private final TenantMapper tenantMapper;

    public TenantController(TenantService tenantService, TenantMapper tenantMapper) {
        this.tenantService = tenantService;
        this.tenantMapper = tenantMapper;
    }

    /**
     * Create a new tenant.
     * Bootstrapping endpoint — intentionally unauthenticated (no API key exists yet for a new tenant).
     */
    @PostMapping
    public ResponseEntity<TenantConfigurationResponse> createTenant(
            @Valid @RequestBody TenantConfigurationRequest request) {
        log.info("Creating new tenant: {}", request.companyName());

        Result<TenantConfiguration> result = tenantService.createTenant(request.companyName());

        if (result.isFailure()) {
            log.error("Failed to create tenant: {}", result.getError());
            return ResponseEntity.badRequest().build();
        }

        TenantConfiguration tenant = result.getValue().orElseThrow();

        // Apply other fields from request
        if (request.greetingMessage() != null) {
            tenant.setGreetingMessage(request.greetingMessage());
        }
        if (request.voiceId() != null) {
            tenant.setVoiceId(request.voiceId());
        }
        if (request.customSystemPrompt() != null) {
            tenant.setCustomSystemPrompt(request.customSystemPrompt());
        }
        if (request.calendarConfig() != null) {
            tenant.setCalendarConfig(tenantMapper.toEntity(request.calendarConfig()));
        }
        if (request.escalationPolicy() != null) {
            tenant.setEscalationPolicy(tenantMapper.toEntity(request.escalationPolicy()));
        }
        if (request.plan() != null) {
            tenant.setPlan(request.plan());
        }

        Result<TenantConfiguration> updateResult = tenantService.updateTenant(tenant.getTenantId(), tenant);

        if (updateResult.isFailure()) {
            log.error("Failed to update tenant after creation: {}", updateResult.getError());
            return ResponseEntity.badRequest().build();
        }

        TenantConfigurationResponse response = tenantMapper.toResponse(updateResult.getValue().orElseThrow());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Get tenant by ID.
     */
    @GetMapping("/{id}")
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public ResponseEntity<TenantConfigurationResponse> getTenant(
            Authentication authentication,
            @PathVariable String id) {
        UUID principalTenantId = extractTenantId(authentication);
        if (principalTenantId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        if (!principalTenantId.toString().equals(id)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        log.debug("Getting tenant: {}", id);

        TenantId tenantId = TenantId.of(id);
        return tenantService.findById(tenantId)
                .map(tenantMapper::toResponse)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Get current tenant (based on authentication).
     */
    @GetMapping("/current")
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public ResponseEntity<TenantConfigurationResponse> getCurrentTenant(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof ApiKeyPrincipal principal)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        log.debug("Getting current tenant for: {}", principal.tenantId());

        TenantId tenantId = TenantId.of(UUID.fromString(principal.tenantId()));
        return tenantService.findById(tenantId)
                .map(tenantMapper::toResponse)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * List tenants scoped to the authenticated caller's own tenant.
     */
    @GetMapping
    public ResponseEntity<List<TenantSummaryResponse>> listTenants(Authentication authentication) {
        UUID principalTenantId = extractTenantId(authentication);
        if (principalTenantId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return tenantService.findById(TenantId.of(principalTenantId))
                .map(tenantMapper::toSummaryResponse)
                .map(response -> ResponseEntity.ok(List.of(response)))
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Update tenant configuration.
     */
    @PutMapping("/{id}")
    public ResponseEntity<TenantConfigurationResponse> updateTenant(
            Authentication authentication,
            @PathVariable String id,
            @Valid @RequestBody TenantConfigurationRequest request) {
        UUID principalTenantId = extractTenantId(authentication);
        if (principalTenantId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        if (!principalTenantId.toString().equals(id)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        log.info("Updating tenant: {}", id);

        TenantId tenantId = TenantId.of(id);

        // Fetch existing tenant to avoid creating new entity
        Optional<TenantConfiguration> existingOpt = tenantService.findById(tenantId);
        if (existingOpt.isEmpty()) {
            log.error("Tenant not found: {}", id);
            return ResponseEntity.notFound().build();
        }

        // Map fields from request to existing entity
        TenantConfiguration updates = existingOpt.get();
        if (request.companyName() != null) {
            updates.updateCompanyName(request.companyName());
        }
        if (request.greetingMessage() != null) {
            updates.setGreetingMessage(request.greetingMessage());
        }
        if (request.voiceId() != null) {
            updates.setVoiceId(request.voiceId());
        }
        if (request.customSystemPrompt() != null) {
            updates.setCustomSystemPrompt(request.customSystemPrompt());
        }
        if (request.calendarConfig() != null) {
            updates.setCalendarConfig(tenantMapper.toEntity(request.calendarConfig()));
        }
        if (request.escalationPolicy() != null) {
            updates.setEscalationPolicy(tenantMapper.toEntity(request.escalationPolicy()));
        }
        if (request.plan() != null) {
            updates.setPlan(request.plan());
        }

        Result<TenantConfiguration> result = tenantService.updateTenant(tenantId, updates);

        if (result.isFailure()) {
            log.error("Failed to update tenant {}: {}", id, result.getError());
            return ResponseEntity.badRequest().build();
        }

        TenantConfigurationResponse response = tenantMapper.toResponse(result.getValue().orElseThrow());
        return ResponseEntity.ok(response);
    }

    /**
     * Update business hours for a specific day.
     */
    @PatchMapping("/{id}/business-hours")
    public ResponseEntity<TenantConfigurationResponse> updateBusinessHours(
            Authentication authentication,
            @PathVariable String id,
            @Valid @RequestBody BusinessHoursRequest request) {
        UUID principalTenantId = extractTenantId(authentication);
        if (principalTenantId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        if (!principalTenantId.toString().equals(id)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        log.info("Updating business hours for tenant {}: {} - {}", id, request.dayOfWeek(),
                request.closed() ? "CLOSED" : request.openTime() + " to " + request.closeTime());

        TenantId tenantId = TenantId.of(id);
        Result<TenantConfiguration> result;

        if (request.closed()) {
            result = tenantService.setBusinessHoursClosed(tenantId, request.dayOfWeek());
        } else {
            result = tenantService.setBusinessHours(tenantId, request.dayOfWeek(),
                    request.openTime(), request.closeTime());
        }

        if (result.isFailure()) {
            log.error("Failed to update business hours for {}: {}", id, result.getError());
            return ResponseEntity.notFound().build();
        }

        TenantConfigurationResponse response = tenantMapper.toResponse(result.getValue().orElseThrow());
        return ResponseEntity.ok(response);
    }

    /**
     * Add a new service to tenant.
     */
    @PostMapping("/{id}/services")
    public ResponseEntity<TenantConfigurationResponse> addService(
            Authentication authentication,
            @PathVariable String id,
            @Valid @RequestBody ServiceDefinitionRequest request) {
        UUID principalTenantId = extractTenantId(authentication);
        if (principalTenantId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        if (!principalTenantId.toString().equals(id)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        log.info("Adding service to tenant {}: {}", id, request.name());

        TenantId tenantId = TenantId.of(id);
        ServiceDefinition service = tenantMapper.toEntity(request, tenantId.value());

        Result<TenantConfiguration> result = tenantService.addService(tenantId, service);

        if (result.isFailure()) {
            log.error("Failed to add service to {}: {}", id, result.getError());
            return ResponseEntity.notFound().build();
        }

        TenantConfigurationResponse response = tenantMapper.toResponse(result.getValue().orElseThrow());
        return ResponseEntity.ok(response);
    }

    /**
     * Remove a service from tenant.
     */
    @DeleteMapping("/{id}/services/{serviceId}")
    public ResponseEntity<TenantConfigurationResponse> removeService(
            Authentication authentication,
            @PathVariable String id,
            @PathVariable String serviceId) {
        UUID principalTenantId = extractTenantId(authentication);
        if (principalTenantId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        if (!principalTenantId.toString().equals(id)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        log.info("Removing service {} from tenant {}", serviceId, id);

        TenantId tenantId = TenantId.of(id);
        UUID serviceUuid = UUID.fromString(serviceId);

        Result<TenantConfiguration> result = tenantService.removeService(tenantId, serviceUuid);

        if (result.isFailure()) {
            log.error("Failed to remove service {} from {}: {}", serviceId, id, result.getError());
            return ResponseEntity.notFound().build();
        }

        TenantConfigurationResponse response = tenantMapper.toResponse(result.getValue().orElseThrow());
        return ResponseEntity.ok(response);
    }

    /**
     * Add FAQ entry.
     */
    @PostMapping("/{id}/faq")
    public ResponseEntity<TenantConfigurationResponse> addFaqEntry(
            Authentication authentication,
            @PathVariable String id,
            @RequestBody FaqEntryRequest request) {
        UUID principalTenantId = extractTenantId(authentication);
        if (principalTenantId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        if (!principalTenantId.toString().equals(id)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        log.info("Adding FAQ entry to tenant {}: {}", id, request.question());

        TenantId tenantId = TenantId.of(id);
        Result<TenantConfiguration> result = tenantService.addFaqEntry(tenantId,
                request.question(), request.answer());

        if (result.isFailure()) {
            log.error("Failed to add FAQ entry to {}: {}", id, result.getError());
            return ResponseEntity.notFound().build();
        }

        TenantConfigurationResponse response = tenantMapper.toResponse(result.getValue().orElseThrow());
        return ResponseEntity.ok(response);
    }

    /**
     * Remove FAQ entry.
     */
    @DeleteMapping("/{id}/faq")
    public ResponseEntity<TenantConfigurationResponse> removeFaqEntry(
            Authentication authentication,
            @PathVariable String id,
            @RequestParam String question) {
        UUID principalTenantId = extractTenantId(authentication);
        if (principalTenantId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        if (!principalTenantId.toString().equals(id)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        log.info("Removing FAQ entry from tenant {}: {}", id, question);

        TenantId tenantId = TenantId.of(id);
        Result<TenantConfiguration> result = tenantService.removeFaqEntry(tenantId, question);

        if (result.isFailure()) {
            log.error("Failed to remove FAQ entry from {}: {}", id, result.getError());
            return ResponseEntity.notFound().build();
        }

        TenantConfigurationResponse response = tenantMapper.toResponse(result.getValue().orElseThrow());
        return ResponseEntity.ok(response);
    }

    /**
     * Delete tenant.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTenant(
            Authentication authentication,
            @PathVariable String id) {
        UUID principalTenantId = extractTenantId(authentication);
        if (principalTenantId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        if (!principalTenantId.toString().equals(id)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        log.info("Deleting tenant: {}", id);

        TenantId tenantId = TenantId.of(id);
        Result<Void> result = tenantService.deleteTenant(tenantId);

        if (result.isFailure()) {
            log.error("Failed to delete tenant {}: {}", id, result.getError());
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.noContent().build();
    }

    private UUID extractTenantId(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof ApiKeyPrincipal principal)) {
            return null;
        }
        return UUID.fromString(principal.tenantId());
    }
}
