package com.worksphere.secretary.api.e2e;

import com.worksphere.secretary.api.e2e.base.AbstractApiE2ETest;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.hamcrest.Matchers.*;

/**
 * E2E tests for the Call API.
 */
class CallApiE2ETest extends AbstractApiE2ETest {

    @Test
    void shouldReturnEmptyCallsListInitially() {
        withTenantAuth()
                .when()
                .get("/api/telephony/calls")
                .then()
                .statusCode(200)
                .body("calls", empty())
                .body("totalElements", equalTo(0));
    }

    @Test
    void shouldReturnCallsAfterInboundCallCreated() {
        // Seed a call
        UUID callId = seedCall("COMPLETED");

        withTenantAuth()
                .when()
                .get("/api/telephony/calls")
                .then()
                .statusCode(200)
                .body("calls", hasSize(1))
                .body("totalElements", equalTo(1));
    }

    @Test
    void shouldFilterCallsByStatus() {
        seedCall("COMPLETED");
        seedCall("FAILED");

        withTenantAuth()
                .queryParam("status", "COMPLETED")
                .when()
                .get("/api/telephony/calls")
                .then()
                .statusCode(200)
                .body("calls", hasSize(1))
                .body("calls[0].status", equalTo("COMPLETED"));
    }

    @Test
    void shouldGetSingleCallById() {
        UUID callId = seedCall("COMPLETED");

        withTenantAuth()
                .when()
                .get("/api/telephony/calls/" + callId)
                .then()
                .statusCode(200)
                .body("id", notNullValue());
    }

    @Test
    void shouldReturn404ForNonExistentCall() {
        withTenantAuth()
                .when()
                .get("/api/telephony/calls/" + UUID.randomUUID())
                .then()
                .statusCode(404);
    }

    @Test
    void shouldReturnCallStatistics() {
        seedCall("COMPLETED");
        seedCall("COMPLETED");
        seedCall("FAILED");

        withTenantAuth()
                .when()
                .get("/api/telephony/calls/statistics")
                .then()
                .statusCode(200)
                .body("totalCalls", greaterThanOrEqualTo(3))
                .body("completedCalls", greaterThanOrEqualTo(2))
                .body("failedCalls", greaterThanOrEqualTo(1));
    }

    @Test
    void shouldRequireAuthentication() {
        withoutAuth()
                .when()
                .get("/api/telephony/calls")
                .then()
                .statusCode(401);
    }

    @Test
    void shouldFilterCallsByDateRange() {
        seedCall("COMPLETED");

        withTenantAuth()
                .queryParam("startDate", "2020-01-01T00:00:00")
                .queryParam("endDate", "2030-12-31T23:59:59")
                .when()
                .get("/api/telephony/calls")
                .then()
                .statusCode(200)
                .body("calls", hasSize(1));
    }

    // Helper: seed a call record
    private UUID seedCall(String status) {
        UUID callId = UUID.randomUUID();
        String callSid = "CA" + UUID.randomUUID().toString().replace("-", "").substring(0, 32);

        jdbcTemplate.update("""
                INSERT INTO calls (
                    id, tenant_id, twilio_call_sid, caller_id, direction, status,
                    started_at, ended_at, duration, created_at, updated_at
                ) VALUES (?, ?, ?, ?, 'INBOUND', ?, NOW(), NOW(), 120, NOW(), NOW())
                """,
                callId, testTenantId, callSid, "+48123456789", status);

        return callId;
    }
}
