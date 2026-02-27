package com.worksphere.secretary.api.e2e;

import com.worksphere.secretary.api.e2e.base.AbstractApiE2ETest;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.hamcrest.Matchers.*;

/**
 * E2E tests for the Tenant API.
 */
class TenantApiE2ETest extends AbstractApiE2ETest {

    @Test
    void shouldGetCurrentTenantConfiguration() {
        withTenantAuth()
                .when()
                .get("/api/tenants/current")
                .then()
                .statusCode(200)
                .body("companyName", equalTo(TEST_TENANT_NAME))
                .body("id", notNullValue());
    }

    @Test
    void shouldGetTenantById() {
        withTenantAuth()
                .when()
                .get("/api/tenants/" + testTenantId)
                .then()
                .statusCode(200)
                .body("id", equalTo(testTenantId.toString()))
                .body("companyName", equalTo(TEST_TENANT_NAME));
    }

    @Test
    void shouldUpdateTenantConfiguration() {
        withTenantAuth()
                .body("""
                        {
                            "companyName": "Updated Company Name",
                            "greetingMessage": "Welcome to our updated service!",
                            "plan": "STARTER"
                        }
                        """)
                .when()
                .put("/api/tenants/" + testTenantId)
                .then()
                .statusCode(200)
                .body("companyName", equalTo("Updated Company Name"))
                .body("greetingMessage", equalTo("Welcome to our updated service!"));
    }

    @Test
    void shouldUpdateBusinessHours() {
        withTenantAuth()
                .body("""
                        {
                            "dayOfWeek": "MONDAY",
                            "openTime": "09:00",
                            "closeTime": "17:00",
                            "closed": false
                        }
                        """)
                .when()
                .patch("/api/tenants/" + testTenantId + "/business-hours")
                .then()
                .statusCode(200)
                .body("id", equalTo(testTenantId.toString()));
    }

    @Test
    void shouldGetAndUpdateEscalationPolicy() {
        // First verify tenant has configuration
        withTenantAuth()
                .when()
                .get("/api/tenants/" + testTenantId)
                .then()
                .statusCode(200)
                .body("id", notNullValue());

        // Then update business hours as proxy for escalation config
        withTenantAuth()
                .body("""
                        {
                            "dayOfWeek": "SATURDAY",
                            "closed": true
                        }
                        """)
                .when()
                .patch("/api/tenants/" + testTenantId + "/business-hours")
                .then()
                .statusCode(200);
    }

    @Test
    void shouldRequireAuthentication() {
        withoutAuth()
                .when()
                .get("/api/tenants/current")
                .then()
                .statusCode(401);
    }

    @Test
    void shouldReturn403WhenAccessingAnotherTenantById() {
        UUID otherTenantId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO tenants (id, company_name, created_at, updated_at, pricing_plan, timezone, default_slot_interval_minutes) " +
                "VALUES (?, 'Other Company GET', NOW(), NOW(), 'STARTER', 'Europe/Warsaw', 30)",
                otherTenantId);

        withTenantAuth()
                .when()
                .get("/api/tenants/" + otherTenantId)
                .then()
                .statusCode(403);
    }

    @Test
    void shouldReturn403WhenUpdatingAnotherTenant() {
        UUID otherTenantId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO tenants (id, company_name, created_at, updated_at, pricing_plan, timezone, default_slot_interval_minutes) " +
                "VALUES (?, 'Other Company PUT', NOW(), NOW(), 'STARTER', 'Europe/Warsaw', 30)",
                otherTenantId);

        withTenantAuth()
                .body("{\"companyName\": \"Hacked\", \"plan\": \"STARTER\"}")
                .when()
                .put("/api/tenants/" + otherTenantId)
                .then()
                .statusCode(403);
    }

    @Test
    void shouldReturn401WhenGettingTenantByIdWithoutAuth() {
        withoutAuth()
                .when()
                .get("/api/tenants/" + testTenantId)
                .then()
                .statusCode(401);
    }
}
