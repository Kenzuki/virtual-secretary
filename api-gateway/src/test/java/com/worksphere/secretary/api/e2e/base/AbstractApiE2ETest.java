package com.worksphere.secretary.api.e2e.base;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static io.restassured.RestAssured.given;

/**
 * Base class for REST Assured E2E tests.
 * Provides TestContainers (PostgreSQL), WireMock, and auth helpers.
 * <p>
 * Authentication is database-backed via api_keys table.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.cache.type=none",
                "spring.cache.redis.enable-statistics=false"
        }
)
@ActiveProfiles("e2e")
public abstract class AbstractApiE2ETest {

    static final PostgreSQLContainer postgres = new PostgreSQLContainer("pgvector/pgvector:pg16")
            .withDatabaseName("secretary_test")
            .withUsername("test")
            .withPassword("test");

    static WireMockServer wireMockServer;

    static {
        postgres.start();
    }

    @LocalServerPort
    int port;

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    // Demo API key and tenant (matches ApiKeyAuthenticationService hardcoded values)
    protected static final String TEST_API_KEY = "sk_demo_12345";
    protected static final String TEST_TENANT_NAME = "Salon Piękności Afrodyta";
    protected static final UUID TEST_TENANT_ID = UUID.fromString("550e8400-e29b-41d4-a716-446655440001");
    protected UUID testTenantId;

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
    }

    @BeforeAll
    static void startWireMock() {
        // Set DEFAULT_TENANT_ID for TwilioWebhookService tenant resolution
        // This matches the hardcoded demo tenant ID in ApiKeyAuthenticationService
        System.setProperty("DEFAULT_TENANT_ID", TEST_TENANT_ID.toString());

        wireMockServer = new WireMockServer(WireMockConfiguration.wireMockConfig().port(8090));
        wireMockServer.start();
        configureWireMockStubs();
    }

    @AfterAll
    static void stopWireMock() {
        if (wireMockServer != null) {
            wireMockServer.stop();
        }
    }

    @BeforeEach
    void setUp() {
        RestAssured.baseURI = "http://localhost";
        RestAssured.port = port;
        testTenantId = seedTestTenant();
    }

    @AfterEach
    void tearDown() {
        cleanDatabase();
    }

    /**
     * Returns a RestAssured RequestSpecification with tenant API key auth.
     */
    protected RequestSpecification withTenantAuth() {
        return given()
                .header("X-API-Key", TEST_API_KEY)
                .contentType(ContentType.JSON)
                .accept(ContentType.JSON);
    }

    /**
     * Returns a RequestSpecification without auth (for testing 401 responses).
     */
    protected RequestSpecification withoutAuth() {
        return given()
                .contentType(ContentType.JSON)
                .accept(ContentType.JSON);
    }

    /**
     * Seeds the test tenant into the database using the fixed demo tenant ID.
     * This matches the hardcoded tenant in ApiKeyAuthenticationService.
     */
    protected UUID seedTestTenant() {
        jdbcTemplate.update("""
                INSERT INTO tenants (
                    id, company_name, created_at, updated_at,
                    greeting_message, voice_id, pricing_plan,
                    timezone, default_slot_interval_minutes
                ) VALUES (?, ?, NOW(), NOW(), ?, ?, 'STARTER', 'Europe/Warsaw', 30)
                ON CONFLICT (id) DO UPDATE SET
                    company_name = EXCLUDED.company_name,
                    greeting_message = EXCLUDED.greeting_message,
                    voice_id = EXCLUDED.voice_id,
                    pricing_plan = EXCLUDED.pricing_plan,
                    monthly_minutes_used = 0,
                    updated_at = NOW()
                """,
                TEST_TENANT_ID,
                TEST_TENANT_NAME,
                "Hello, how can I help you?",
                "test_voice_id"
        );

        String keyHash = computeSha256Hex(TEST_API_KEY);
        Integer keyCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM api_keys WHERE key_hash = ?", Integer.class, keyHash);
        if (keyCount == null || keyCount == 0) {
            jdbcTemplate.update(
                    "INSERT INTO api_keys (id, tenant_id, key_hash, name, created_at) " +
                    "VALUES (gen_random_uuid(), ?, ?, 'Test API Key', NOW())",
                    TEST_TENANT_ID, keyHash);
        }

        return TEST_TENANT_ID;
    }

    /**
     * Cleans all test data between tests (but keeps tenant for subsequent tests in same class).
     */
    protected void cleanDatabase() {
        jdbcTemplate.execute("DELETE FROM services WHERE true");
        jdbcTemplate.execute("DELETE FROM business_hours WHERE true");
        jdbcTemplate.execute("DELETE FROM knowledge_entries WHERE true");
        jdbcTemplate.execute("DELETE FROM appointments WHERE true");
        jdbcTemplate.execute("DELETE FROM calls WHERE true");
        jdbcTemplate.execute("DELETE FROM api_keys WHERE true");
    }

    private static String computeSha256Hex(String input) {
        // Must match ApiKeyHasher: HMAC-SHA256 with the application pepper
        String secret = System.getProperty("API_KEY_HASH_SECRET",
                System.getenv("API_KEY_HASH_SECRET") != null
                        ? System.getenv("API_KEY_HASH_SECRET")
                        : "dev-insecure-default-change-in-prod");
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException("HmacSHA256 not available", e);
        }
    }

    /**
     * Configure WireMock stubs for external services.
     */
    private static void configureWireMockStubs() {
        // Deepgram STT stub
        wireMockServer.stubFor(post(urlPathMatching("/deepgram.*"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {
                                    "results": {
                                        "channels": [{
                                            "alternatives": [{
                                                "transcript": "Hello, I would like to make an appointment",
                                                "confidence": 0.95
                                            }]
                                        }]
                                    }
                                }
                                """)));

        // ElevenLabs TTS stub
        wireMockServer.stubFor(post(urlPathMatching("/elevenlabs.*"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "audio/mpeg")
                        .withBody(new byte[]{0x49, 0x44, 0x33})));

        // Claude API stub
        wireMockServer.stubFor(post(urlPathMatching("/claude.*"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {
                                    "id": "msg_test123",
                                    "type": "message",
                                    "role": "assistant",
                                    "content": [{
                                        "type": "text",
                                        "text": "I can help you with that appointment."
                                    }],
                                    "model": "claude-3-5-sonnet-20241022",
                                    "usage": {"input_tokens": 10, "output_tokens": 15}
                                }
                                """)));

        // Twilio status callback stub
        wireMockServer.stubFor(post(urlPathMatching("/twilio.*"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"status\": \"queued\"}")));
    }
}
