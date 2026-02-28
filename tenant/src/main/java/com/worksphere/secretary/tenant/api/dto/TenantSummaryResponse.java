package com.worksphere.secretary.tenant.api.dto;

import com.worksphere.secretary.tenant.domain.PricingPlan;

import java.time.Instant;

/**
 * Lightweight response DTO for tenant list views. Contains identification fields only — no credentials, prompts, or nested config.
 */
public record TenantSummaryResponse(
        String id,
        String companyName,
        PricingPlan plan,
        int monthlyMinutesUsed,
        Instant createdAt,
        Instant updatedAt
) {}
