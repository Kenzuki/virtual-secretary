package com.worksphere.secretary.tenant.api.dto;

import com.worksphere.secretary.tenant.domain.EscalationPolicy;
import jakarta.validation.constraints.Pattern;

/**
 * DTO for escalation policy configuration.
 */
public record EscalationPolicyDto(
        EscalationPolicy.Strategy strategy,

        @Pattern(
            regexp = "^\\+[1-9]\\d{1,14}$",
            message = "Transfer number must be in E.164 format (e.g. +14155552671)"
        )
        String transferNumber,

        String voicemailGreeting,
        boolean enabled
) {
}