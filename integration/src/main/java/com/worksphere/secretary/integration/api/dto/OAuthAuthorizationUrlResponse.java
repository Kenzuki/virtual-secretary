package com.worksphere.secretary.integration.api.dto;

/**
 * Response containing the OAuth authorization URL.
 */
public record OAuthAuthorizationUrlResponse(
    String authorizationUrl,
    String state
) {}
