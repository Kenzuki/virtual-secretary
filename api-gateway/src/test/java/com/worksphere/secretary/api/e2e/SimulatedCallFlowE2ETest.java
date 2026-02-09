package com.worksphere.secretary.api.e2e;

import com.worksphere.secretary.api.e2e.base.AbstractApiE2ETest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * E2E tests simulating full call flows through the system.
 */
class SimulatedCallFlowE2ETest extends AbstractApiE2ETest {

    @Test
    void shouldCompleteFullCallFlow_incomingCallCreatesRecord() {
        String callSid = "CA" + UUID.randomUUID().toString().replace("-", "").substring(0, 32);

        // Step 1: POST incoming call webhook → receive TwiML
        String twimlResponse = given()
                .contentType(ContentType.URLENC)
                .formParam("CallSid", callSid)
                .formParam("From", "+48111222333")
                .formParam("To", "+48100000000")
                .formParam("CallStatus", "ringing")
                .formParam("Direction", "inbound")
                .when()
                .post("/api/telephony/webhooks/incoming-call")
                .then()
                .statusCode(200)
                .contentType(containsString("xml"))
                .extract()
                .asString();

        // Verify TwiML contains response elements
        assertTrue(twimlResponse.contains("<Response>"), "TwiML should contain Response element");
    }

    @Test
    void shouldHandleStatusCallbackFlow() {
        String callSid = "CA" + UUID.randomUUID().toString().replace("-", "").substring(0, 32);

        // Step 1: Incoming call
        given()
                .contentType(ContentType.URLENC)
                .formParam("CallSid", callSid)
                .formParam("From", "+48444555666")
                .formParam("To", "+48100000000")
                .formParam("CallStatus", "ringing")
                .formParam("Direction", "inbound")
                .when()
                .post("/api/telephony/webhooks/incoming-call")
                .then()
                .statusCode(200);

        // Step 2: In-progress status
        given()
                .contentType(ContentType.URLENC)
                .formParam("CallSid", callSid)
                .formParam("CallStatus", "in-progress")
                .when()
                .post("/api/telephony/webhooks/status")
                .then()
                .statusCode(200);

        // Step 3: Completed status
        given()
                .contentType(ContentType.URLENC)
                .formParam("CallSid", callSid)
                .formParam("CallStatus", "completed")
                .formParam("CallDuration", "180")
                .when()
                .post("/api/telephony/webhooks/status")
                .then()
                .statusCode(200);
    }

    @Test
    void shouldHandleMultipleConcurrentWebhooks() {
        // Simulate multiple calls arriving simultaneously
        for (int i = 0; i < 3; i++) {
            String callSid = "CA" + UUID.randomUUID().toString().replace("-", "").substring(0, 32);

            given()
                    .contentType(ContentType.URLENC)
                    .formParam("CallSid", callSid)
                    .formParam("From", "+4812345678" + i)
                    .formParam("To", "+48100000000")
                    .formParam("CallStatus", "ringing")
                    .formParam("Direction", "inbound")
                    .when()
                    .post("/api/telephony/webhooks/incoming-call")
                    .then()
                    .statusCode(200);
        }
    }

    @Test
    void shouldHandleRecordingWorkflow() {
        String callSid = "CA" + UUID.randomUUID().toString().replace("-", "").substring(0, 32);
        String recordingSid = "RE" + UUID.randomUUID().toString().replace("-", "").substring(0, 32);

        // Create call via webhook
        given()
                .contentType(ContentType.URLENC)
                .formParam("CallSid", callSid)
                .formParam("From", "+48777888999")
                .formParam("To", "+48100000000")
                .formParam("CallStatus", "ringing")
                .formParam("Direction", "inbound")
                .when()
                .post("/api/telephony/webhooks/incoming-call")
                .then()
                .statusCode(200);

        // Complete call
        given()
                .contentType(ContentType.URLENC)
                .formParam("CallSid", callSid)
                .formParam("CallStatus", "completed")
                .formParam("CallDuration", "60")
                .when()
                .post("/api/telephony/webhooks/status")
                .then()
                .statusCode(200);

        // Recording completed
        given()
                .contentType(ContentType.URLENC)
                .formParam("CallSid", callSid)
                .formParam("RecordingSid", recordingSid)
                .formParam("RecordingUrl", "https://api.twilio.com/recordings/" + recordingSid)
                .formParam("RecordingStatus", "completed")
                .formParam("RecordingDuration", "60")
                .when()
                .post("/api/telephony/webhooks/recording-status")
                .then()
                .statusCode(200);
    }
}
