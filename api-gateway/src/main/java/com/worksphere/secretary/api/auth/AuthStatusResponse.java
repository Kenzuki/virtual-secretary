package com.worksphere.secretary.api.auth;

/**
 * Response for GET /api/auth/status and POST /api/auth/login.
 */
public record AuthStatusResponse(boolean authenticated, String tenantId, String tenantName) {

    public static AuthStatusResponse unauthenticated() {
        return new AuthStatusResponse(false, null, null);
    }
}
