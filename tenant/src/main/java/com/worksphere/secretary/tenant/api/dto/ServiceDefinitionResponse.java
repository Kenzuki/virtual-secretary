package com.worksphere.secretary.tenant.api.dto;

import java.math.BigDecimal;

/**
 * Response DTO for service definition.
 */
public record ServiceDefinitionResponse(
        String id,
        String name,
        String description,
        int durationMinutes,
        BigDecimal price,
        boolean active
) {
}