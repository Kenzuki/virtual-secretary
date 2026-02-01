package com.worksphere.secretary.integration.infrastructure.web;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.integration.api.dto.OAuthAuthorizationUrlResponse;
import com.worksphere.secretary.integration.api.dto.OAuthStatusResponse;
import com.worksphere.secretary.integration.application.GoogleOAuthService;
import com.worksphere.secretary.integration.application.OAuthTokenService;
import com.worksphere.secretary.integration.domain.CalendarProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for Google Calendar OAuth 2.0 flow.
 */
@RestController
@RequestMapping("/api/v1/integration/google-calendar/oauth")
public class GoogleCalendarOAuthController {

    private static final Logger logger = LoggerFactory.getLogger(GoogleCalendarOAuthController.class);

    private final GoogleOAuthService oauthService;
    private final OAuthTokenService tokenService;

    public GoogleCalendarOAuthController(
            GoogleOAuthService oauthService,
            OAuthTokenService tokenService) {
        this.oauthService = oauthService;
        this.tokenService = tokenService;
    }

    /**
     * Initiates OAuth flow by generating authorization URL.
     *
     * @param tenantId The tenant initiating the OAuth flow
     * @return Authorization URL to redirect the user to
     */
    @PostMapping("/authorize")
    public ResponseEntity<OAuthAuthorizationUrlResponse> initiateAuthorization(
            @RequestParam String tenantId) {

        logger.info("Initiating OAuth authorization for tenant={}", tenantId);

        Result<GoogleOAuthService.AuthorizationUrlData> result =
            oauthService.getAuthorizationUrl(TenantId.of(tenantId));

        if (result.isFailure()) {
            logger.error("Failed to initiate authorization for tenant={}: {}",
                tenantId, result.getError().orElse("Unknown error"));
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }

        GoogleOAuthService.AuthorizationUrlData data = result.getValue()
            .orElseThrow(() -> new IllegalStateException("Success result has no value"));
        return ResponseEntity.ok(new OAuthAuthorizationUrlResponse(
            data.url(),
            data.state()
        ));
    }

    /**
     * Handles OAuth callback from Google after user authorization.
     *
     * @param code OAuth authorization code
     * @param state State parameter for validation
     * @param error Optional error from OAuth provider
     * @return Success or error response
     */
    @GetMapping("/callback")
    public ResponseEntity<String> handleCallback(
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String error) {

        logger.info("Received OAuth callback with state={}", state);

        if (error != null) {
            logger.warn("OAuth callback received error: {}", error);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body("OAuth authorization failed");
        }

        if (code == null || state == null) {
            logger.warn("OAuth callback missing code or state");
            return ResponseEntity.badRequest()
                .body("Invalid OAuth callback: missing code or state");
        }

        Result<Void> result = oauthService.handleCallback(code, state);

        if (result.isFailure()) {
            String errorMessage = result.getError().orElse("Unknown error");
            logger.error("Failed to complete OAuth callback: {}", errorMessage);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body("OAuth callback processing failed");
        }

        logger.info("Successfully completed OAuth callback");
        return ResponseEntity.ok("Google Calendar successfully connected!");
    }

    /**
     * Checks OAuth connection status for a tenant.
     *
     * @param tenantId The tenant to check
     * @return Connection status
     */
    @GetMapping("/status")
    public ResponseEntity<OAuthStatusResponse> getConnectionStatus(
            @RequestParam String tenantId) {

        logger.debug("Checking OAuth status for tenant={}", tenantId);

        TenantId tenant = TenantId.of(tenantId);
        boolean connected = tokenService.hasActiveConnection(tenant, CalendarProvider.GOOGLE_CALENDAR);

        return ResponseEntity.ok(new OAuthStatusResponse(
            CalendarProvider.GOOGLE_CALENDAR,
            connected,
            connected ? "calendar, calendar.events" : null
        ));
    }

    /**
     * Revokes OAuth access for a tenant.
     *
     * @param tenantId The tenant to revoke access for
     * @return Success or error response
     */
    @DeleteMapping("/revoke")
    public ResponseEntity<Void> revokeAccess(@RequestParam String tenantId) {

        logger.info("Revoking OAuth access for tenant={}", tenantId);

        Result<Void> result = tokenService.revokeAccess(
            TenantId.of(tenantId),
            CalendarProvider.GOOGLE_CALENDAR
        );

        if (result.isFailure()) {
            logger.error("Failed to revoke access for tenant={}: {}",
                tenantId, result.getError().orElse("Unknown error"));
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }

        logger.info("Successfully revoked OAuth access for tenant={}", tenantId);
        return ResponseEntity.noContent().build();
    }
}
