package com.worksphere.secretary.integration.api.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request DTO for OAuth callback handling.
 */
public record OAuthCallbackRequest(
    @NotBlank(message = "Authorization code is required")
    String code,

    String state,

    String error,

    String errorDescription
) {
    public boolean hasError() {
        return error != null && !error.isBlank();
    }
}
