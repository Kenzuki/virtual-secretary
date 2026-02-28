package com.worksphere.secretary.api.e2e;

import com.worksphere.secretary.api.e2e.base.AbstractApiE2ETest;
import com.worksphere.secretary.booking.infrastructure.security.EncryptedStringConverter;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.hamcrest.Matchers.*;

/**
 * E2E tests for the Appointment API.
 */
class AppointmentApiE2ETest extends AbstractApiE2ETest {

    @Test
    void shouldListAppointments() {
        seedAppointment("SCHEDULED");
        seedAppointment("CONFIRMED");

        withTenantAuth()
                .when()
                .get("/api/appointments")
                .then()
                .statusCode(200)
                .body("content", hasSize(2))
                .body("totalElements", equalTo(2));
    }

    @Test
    void shouldFilterAppointmentsByStatus() {
        seedAppointment("SCHEDULED");
        seedAppointment("CANCELLED");

        withTenantAuth()
                .queryParam("status", "SCHEDULED")
                .when()
                .get("/api/appointments")
                .then()
                .statusCode(200)
                .body("content", hasSize(1))
                .body("content[0].status", equalTo("SCHEDULED"));
    }

    @Test
    void shouldGetAppointmentById() {
        UUID appointmentId = seedAppointment("SCHEDULED");

        withTenantAuth()
                .when()
                .get("/api/appointments/" + appointmentId)
                .then()
                .statusCode(200)
                .body("id", equalTo(appointmentId.toString()))
                .body("status", equalTo("SCHEDULED"));
    }

    @Test
    void shouldReturn404ForNonExistentAppointment() {
        withTenantAuth()
                .when()
                .get("/api/appointments/" + UUID.randomUUID())
                .then()
                .statusCode(404);
    }

    @Test
    void shouldRescheduleAppointment() {
        UUID appointmentId = seedAppointment("SCHEDULED");

        withTenantAuth()
                .body("""
                        {
                            "startTime": "2026-03-16T10:00:00",
                            "durationMinutes": 60,
                            "reason": "Customer request"
                        }
                        """)
                .when()
                .patch("/api/appointments/" + appointmentId + "/reschedule")
                .then()
                .statusCode(200)
                .body("status", equalTo("RESCHEDULED"));
    }

    @Test
    void shouldCancelAppointment() {
        UUID appointmentId = seedAppointment("SCHEDULED");

        withTenantAuth()
                .body("""
                        {
                            "reason": "Customer cancelled"
                        }
                        """)
                .when()
                .patch("/api/appointments/" + appointmentId + "/cancel")
                .then()
                .statusCode(200)
                .body("status", equalTo("CANCELLED"));
    }

    @Test
    void shouldConfirmAppointment() {
        UUID appointmentId = seedAppointment("SCHEDULED");

        withTenantAuth()
                .when()
                .patch("/api/appointments/" + appointmentId + "/confirm")
                .then()
                .statusCode(200)
                .body("status", equalTo("CONFIRMED"));
    }

    @Test
    void shouldReturnAppointmentStatistics() {
        seedAppointment("SCHEDULED");
        seedAppointment("COMPLETED");
        seedAppointment("CANCELLED");

        withTenantAuth()
                .when()
                .get("/api/appointments/statistics")
                .then()
                .statusCode(200)
                .body("totalAppointments", greaterThanOrEqualTo(3))
                .body("completedAppointments", greaterThanOrEqualTo(1))
                .body("cancelledAppointments", greaterThanOrEqualTo(1));
    }

    @Test
    void shouldRequireAuthentication() {
        withoutAuth()
                .when()
                .get("/api/appointments")
                .then()
                .statusCode(401);
    }

    @Test
    void shouldFilterAppointmentsByDateRange() {
        seedAppointment("SCHEDULED");

        withTenantAuth()
                .queryParam("startDate", "2020-01-01T00:00:00")
                .queryParam("endDate", "2030-12-31T23:59:59")
                .when()
                .get("/api/appointments")
                .then()
                .statusCode(200)
                .body("content", hasSize(1));
    }

    // Helper: seed appointment record
    private UUID seedAppointment(String status) {
        UUID appointmentId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();

        EncryptedStringConverter converter = new EncryptedStringConverter();
        String encName = converter.convertToDatabaseColumn("Jan Kowalski");
        String encPhone = converter.convertToDatabaseColumn("+48123456789");

        jdbcTemplate.update("""
                INSERT INTO appointments (
                    id, tenant_id, customer_id, customer_name, customer_phone,
                    service_name, service_duration, status, start_time, duration,
                    created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, 'Konsultacja', 60, ?,
                          '2025-06-15 10:00:00', 60, NOW(), NOW())
                """,
                appointmentId, testTenantId, customerId, encName, encPhone, status);

        return appointmentId;
    }
}
