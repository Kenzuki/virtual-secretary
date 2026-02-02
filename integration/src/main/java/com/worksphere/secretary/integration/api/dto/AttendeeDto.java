package com.worksphere.secretary.integration.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record AttendeeDto(
    @NotBlank(message = "email is required")
    @Email(message = "email must be valid")
    String email,

    String displayName,

    String responseStatus,

    boolean organizer
) {}
