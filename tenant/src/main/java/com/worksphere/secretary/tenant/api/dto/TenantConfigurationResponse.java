package com.worksphere.secretary.tenant.api.dto;

import com.worksphere.secretary.tenant.domain.PricingPlan;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Response DTO for tenant configuration.
 */
public record TenantConfigurationResponse(
        String id,
        String companyName,
        String greetingMessage,
        String voiceId,
        String customSystemPrompt,
        Map<String, String> faqEntries,
        CalendarIntegrationResponse calendarConfig,
        EscalationPolicyDto escalationPolicy,
        PricingPlan plan,
        int monthlyMinutesUsed,
        List<BusinessHoursResponse> businessHours,
        List<ServiceDefinitionResponse> services,
        Instant createdAt,
        Instant updatedAt
) {
}