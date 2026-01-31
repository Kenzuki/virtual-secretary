package com.worksphere.secretary.api;

import com.worksphere.secretary.infrastructure.security.ApiKeyPrincipal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

/**
 * Health check endpoint for testing infrastructure components.
 */
@RestController
@RequestMapping("/api/health")
public class HealthController {

    private static final Logger log = LoggerFactory.getLogger(HealthController.class);

    @GetMapping
    public ResponseEntity<Map<String, Object>> health(Authentication authentication) {
        log.info("Health check requested");

        String tenantInfo = "anonymous";
        if (authentication != null && authentication.getPrincipal() instanceof ApiKeyPrincipal principal) {
            tenantInfo = principal.tenantName() + " (" + principal.tenantId() + ")";
            log.debug("Health check from tenant: {}", tenantInfo);
        }

        Map<String, Object> response = Map.of(
                "status", "UP",
                "timestamp", Instant.now(),
                "tenant", tenantInfo,
                "message", "Virtual Secretary API is running"
        );

        return ResponseEntity.ok(response);
    }
}
