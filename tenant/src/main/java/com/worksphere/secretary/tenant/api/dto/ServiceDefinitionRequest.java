package com.worksphere.secretary.tenant.api.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Request DTO for creating or updating service definition.
 */
public record ServiceDefinitionRequest(
        @NotBlank(message = "Service name is required")
        @Size(min = 2, max = 200, message = "Service name must be between 2 and 200 characters")
        String name,

        @Size(max = 1000, message = "Description must not exceed 1000 characters")
        String description,

        @Min(value = 1, message = "Duration must be at least 1 minute")
        int durationMinutes,

        @PositiveOrZero(message = "Price cannot be negative")
        BigDecimal price,

        boolean active
) {
}