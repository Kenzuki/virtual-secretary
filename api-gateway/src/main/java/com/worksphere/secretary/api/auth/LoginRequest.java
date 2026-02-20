package com.worksphere.secretary.api.auth;

import jakarta.validation.constraints.NotBlank;

/**
 * Request body for POST /api/auth/login.
 */
public record LoginRequest(@NotBlank String apiKey) {
}
