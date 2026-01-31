package com.worksphere.secretary.tenant.api.dto;

import com.worksphere.secretary.tenant.domain.EscalationPolicy;

/**
 * DTO for escalation policy configuration.
 */
public record EscalationPolicyDto(
        EscalationPolicy.Strategy strategy,
        String transferNumber,
        String voicemailGreeting,
        boolean enabled
) {
}