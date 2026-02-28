package com.worksphere.secretary.api.e2e;

import com.worksphere.secretary.api.e2e.base.AbstractApiE2ETest;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.anyOf;
import static org.hamcrest.Matchers.equalTo;

/**
 * E2E tests verifying that sensitive actuator endpoints are blocked from tenant-level access.
 *
 * <p>Security boundaries under test:
 * <ul>
 *   <li>{@code /actuator/health} must remain public (load balancer health checks)</li>
 *   <li>{@code /actuator/prometheus} and {@code /actuator/metrics} must return 403 to any caller
 *       — authenticated tenant or anonymous — when {@code require-api-key: true}</li>
 * </ul>
 *
 * <p>{@code denyAll()} is chosen over {@code authenticated()} because it does not hint that
 * supplying credentials would change the outcome, which would be misleading for infrastructure
 * endpoints that are not unlockable by tenant API keys regardless.
 */
class ActuatorSecurityE2ETest extends AbstractApiE2ETest {

    @Test
    void healthEndpoint_shouldBePublic_withoutAuth() {
        // The endpoint must not be blocked by security (200 = healthy, 503 = unhealthy but accessible).
        // In the e2e test environment some health indicators (e.g. Redis) may be absent, so 503 is expected.
        withoutAuth()
                .when()
                .get("/actuator/health")
                .then()
                .statusCode(anyOf(equalTo(200), equalTo(503)));
    }

    @Test
    void prometheusEndpoint_shouldReturn403_withValidApiKey() {
        withTenantAuth()
                .when()
                .get("/actuator/prometheus")
                .then()
                .statusCode(403);
    }

    @Test
    void metricsEndpoint_shouldReturn403_withValidApiKey() {
        withTenantAuth()
                .when()
                .get("/actuator/metrics")
                .then()
                .statusCode(403);
    }

    @Test
    void metricsSubPath_shouldReturn403_withValidApiKey() {
        withTenantAuth()
                .when()
                .get("/actuator/metrics/jvm.memory.used")
                .then()
                .statusCode(403);
    }

    @Test
    void prometheusEndpoint_shouldBeBlocked_withoutAuth() {
        // Spring Security's ExceptionTranslationFilter invokes the authenticationEntryPoint (→ 401)
        // for anonymous users, even when the rule is denyAll(). This is the documented behavior:
        // anonymous AccessDeniedException is treated as "needs to authenticate".
        // The endpoint is blocked regardless — 401 confirms no access is granted.
        withoutAuth()
                .when()
                .get("/actuator/prometheus")
                .then()
                .statusCode(401);
    }
}
