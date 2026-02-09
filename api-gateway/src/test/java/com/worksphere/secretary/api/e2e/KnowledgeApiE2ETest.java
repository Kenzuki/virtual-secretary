package com.worksphere.secretary.api.e2e;

import com.worksphere.secretary.api.e2e.base.AbstractApiE2ETest;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.hamcrest.Matchers.*;

/**
 * E2E tests for the Knowledge API.
 */
class KnowledgeApiE2ETest extends AbstractApiE2ETest {

    @Test
    void shouldCreateKnowledgeEntry() {
        withTenantAuth()
                .body("""
                        {
                            "question": "What are your opening hours?",
                            "answer": "We are open Monday to Friday, 9am to 5pm.",
                            "category": "FAQ",
                            "tags": ["hours", "schedule"]
                        }
                        """)
                .when()
                .post("/api/knowledge")
                .then()
                .statusCode(201)
                .body("question", equalTo("What are your opening hours?"))
                .body("answer", equalTo("We are open Monday to Friday, 9am to 5pm."))
                .body("category", equalTo("FAQ"));
    }

    @Test
    void shouldListKnowledgeEntries() {
        seedKnowledgeEntry("How do I book?", "Call us.");
        seedKnowledgeEntry("What is the price?", "It depends.");

        withTenantAuth()
                .when()
                .get("/api/knowledge")
                .then()
                .statusCode(200)
                .body("content", hasSize(2))
                .body("totalElements", equalTo(2));
    }

    @Test
    void shouldGetKnowledgeEntryById() {
        UUID entryId = seedKnowledgeEntry("Test question?", "Test answer.");

        withTenantAuth()
                .when()
                .get("/api/knowledge/" + entryId)
                .then()
                .statusCode(200)
                .body("id", equalTo(entryId.toString()))
                .body("question", equalTo("Test question?"));
    }

    @Test
    void shouldUpdateKnowledgeEntry() {
        UUID entryId = seedKnowledgeEntry("Old question?", "Old answer.");

        withTenantAuth()
                .body("""
                        {
                            "question": "Updated question?",
                            "answer": "Updated answer.",
                            "category": "FAQ"
                        }
                        """)
                .when()
                .put("/api/knowledge/" + entryId)
                .then()
                .statusCode(200)
                .body("question", equalTo("Updated question?"))
                .body("answer", equalTo("Updated answer."));
    }

    @Test
    void shouldDeleteKnowledgeEntry() {
        UUID entryId = seedKnowledgeEntry("To delete?", "Will be deleted.");

        withTenantAuth()
                .when()
                .delete("/api/knowledge/" + entryId)
                .then()
                .statusCode(204);

        // Verify it's gone
        withTenantAuth()
                .when()
                .get("/api/knowledge/" + entryId)
                .then()
                .statusCode(404);
    }

    @Test
    void shouldSearchKnowledgeByTextQuery() {
        seedKnowledgeEntry("How to book an appointment?", "Call us at +48 123 456 789.");
        seedKnowledgeEntry("What payment methods?", "We accept cash and cards.");

        withTenantAuth()
                .queryParam("q", "book")
                .when()
                .get("/api/knowledge/search")
                .then()
                .statusCode(200)
                .body("$", hasSize(greaterThanOrEqualTo(1)));
    }

    @Test
    void shouldBulkImportKnowledgeEntries() {
        withTenantAuth()
                .body("""
                        {
                            "entries": [
                                {
                                    "question": "What are your opening hours?",
                                    "answer": "We are open Monday to Friday, 9am to 5pm.",
                                    "category": "FAQ"
                                },
                                {
                                    "question": "Do you accept credit cards?",
                                    "answer": "Yes, we accept all major credit cards.",
                                    "category": "FAQ"
                                }
                            ]
                        }
                        """)
                .when()
                .post("/api/knowledge/bulk-import")
                .then()
                .statusCode(201)
                .body("successCount", equalTo(2))
                .body("failureCount", equalTo(0));
    }

    @Test
    void shouldReturn404ForNonExistentEntry() {
        withTenantAuth()
                .when()
                .get("/api/knowledge/" + UUID.randomUUID())
                .then()
                .statusCode(404);
    }

    @Test
    void shouldRequireAuthentication() {
        withoutAuth()
                .when()
                .get("/api/knowledge")
                .then()
                .statusCode(401);
    }

    // Helper: seed knowledge entry
    private UUID seedKnowledgeEntry(String question, String answer) {
        UUID entryId = UUID.randomUUID();

        jdbcTemplate.update("""
                INSERT INTO knowledge_entries (
                    id, tenant_id, question, answer, category, is_active, created_at, updated_at
                ) VALUES (?, ?, ?, ?, 'FAQ', true, NOW(), NOW())
                """,
                entryId, testTenantId, question, answer);

        return entryId;
    }
}
