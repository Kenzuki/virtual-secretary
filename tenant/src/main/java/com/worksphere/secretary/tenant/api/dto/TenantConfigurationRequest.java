package com.worksphere.secretary.tenant.api.dto;

import com.worksphere.secretary.tenant.domain.PricingPlan;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Map;

/**
 * Request DTO for creating or updating tenant configuration.
 */
public record TenantConfigurationRequest(
        @NotBlank(message = "Company name is required")
        @Size(min = 2, max = 200, message = "Company name must be between 2 and 200 characters")
        String companyName,

        @Size(max = 500, message = "Greeting message must not exceed 500 characters")
        String greetingMessage,

        @Size(max = 100, message = "Voice ID must not exceed 100 characters")
        String voiceId,

        String customSystemPrompt,

        Map<String, String> faqEntries,

        @Valid
        CalendarIntegrationDto calendarConfig,

        @Valid
        EscalationPolicyDto escalationPolicy,

        @NotNull(message = "Pricing plan is required")
        PricingPlan plan
) {
}