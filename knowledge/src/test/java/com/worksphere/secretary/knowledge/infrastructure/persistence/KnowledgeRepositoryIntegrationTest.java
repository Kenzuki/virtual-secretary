package com.worksphere.secretary.knowledge.infrastructure.persistence;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.knowledge.domain.Embedding;
import com.worksphere.secretary.knowledge.domain.KnowledgeCategory;
import com.worksphere.secretary.knowledge.domain.KnowledgeEntry;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for KnowledgeRepository using Testcontainers with pgvector.
 */
@SpringBootTest(classes = com.worksphere.secretary.knowledge.TestApplication.class)
@Testcontainers
@Transactional
class KnowledgeRepositoryIntegrationTest {

    @Container
    static PostgreSQLContainer postgres = new PostgreSQLContainer(
        DockerImageName.parse("pgvector/pgvector:pg16")
    )
    .withDatabaseName("test")
    .withUsername("test")
    .withPassword("test");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @BeforeAll
    static void runMigrations() {
        Flyway flyway = Flyway.configure()
            .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
            .locations("classpath:db/migration")
            .load();
        flyway.migrate();
    }

    @Autowired
    private KnowledgeRepository repository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private UUID tenantAId;
    private UUID tenantBId;

    @BeforeEach
    void setUp() {
        repository.deleteAll();

        // Create test tenants
        tenantAId = UUID.randomUUID();
        tenantBId = UUID.randomUUID();

        jdbcTemplate.update(
            "INSERT INTO tenants (id, company_name) VALUES (?, ?)",
            tenantAId, "Tenant A"
        );
        jdbcTemplate.update(
            "INSERT INTO tenants (id, company_name) VALUES (?, ?)",
            tenantBId, "Tenant B"
        );
    }

    @Test
    void shouldFindBySemanticSimilarity_OrderedByDistance() {
        // Given: entries with different embeddings
        TenantId tenantId = TenantId.of(tenantAId);

        // Create similar vectors (small angle between them)
        float[] queryVector = createNormalizedVector(1.0f, 0.0f, 0.0f);
        float[] similarVector = createNormalizedVector(0.9f, 0.1f, 0.0f);
        float[] dissimilarVector = createNormalizedVector(0.0f, 1.0f, 0.0f);

        KnowledgeEntry similar = createEntry(tenantId, "Similar question?", "Similar answer");
        similar.setEmbedding(Embedding.ofUnsafe(similarVector), "test-model");
        repository.save(similar);

        KnowledgeEntry dissimilar = createEntry(tenantId, "Different question?", "Different answer");
        dissimilar.setEmbedding(Embedding.ofUnsafe(dissimilarVector), "test-model");
        repository.save(dissimilar);

        // When: searching by semantic similarity
        String queryEmbedding = Embedding.ofUnsafe(queryVector).toPgVectorString();
        List<SemanticSearchResult> results = repository.findBySemanticSimilarity(
            tenantAId,
            queryEmbedding,
            2.0, // max distance
            10
        );

        // Then: results ordered by distance (closest first)
        assertThat(results).hasSize(2);

        UUID firstId = results.get(0).getId();
        Double firstDistance = results.get(0).getDistance();

        UUID secondId = results.get(1).getId();
        Double secondDistance = results.get(1).getDistance();

        assertThat(firstId).isEqualTo(similar.getId());
        assertThat(secondId).isEqualTo(dissimilar.getId());
        assertThat(firstDistance).isLessThan(secondDistance);
    }

    @Test
    void shouldConvertDistanceToSimilarity_Correctly() {
        // Given: an entry with identical embedding to query
        TenantId tenantId = TenantId.of(tenantAId);
        float[] vector = createNormalizedVector(1.0f, 0.0f, 0.0f);

        KnowledgeEntry entry = createEntry(tenantId, "Test question?", "Test answer");
        entry.setEmbedding(Embedding.ofUnsafe(vector), "test-model");
        repository.save(entry);

        // When: searching with identical vector
        String queryEmbedding = Embedding.ofUnsafe(vector).toPgVectorString();
        List<SemanticSearchResult> results = repository.findBySemanticSimilarity(
            tenantAId,
            queryEmbedding,
            2.0,
            10
        );

        // Then: distance should be ~0.0 (identical vectors)
        assertThat(results).hasSize(1);
        Double distance = results.getFirst().getDistance();

        // Distance for identical normalized vectors should be close to 0
        assertThat(distance).isCloseTo(0.0, org.assertj.core.api.Assertions.within(0.001));

        // Similarity = 1 - (distance / 2) should be ~1.0
        double similarity = 1.0 - (distance / 2.0);
        assertThat(similarity).isCloseTo(1.0, org.assertj.core.api.Assertions.within(0.001));
    }

    @Test
    void shouldFilterByMaxDistance() {
        // Given: entries with varying distances
        TenantId tenantId = TenantId.of(tenantAId);
        float[] queryVector = createNormalizedVector(1.0f, 0.0f, 0.0f);

        // Very similar (small distance)
        float[] verySimilar = createNormalizedVector(0.95f, 0.05f, 0.0f);
        KnowledgeEntry entry1 = createEntry(tenantId, "Very similar?", "Answer 1");
        entry1.setEmbedding(Embedding.ofUnsafe(verySimilar), "test-model");
        repository.save(entry1);

        // Dissimilar (large distance)
        float[] dissimilar = createNormalizedVector(0.0f, 0.0f, 1.0f);
        KnowledgeEntry entry2 = createEntry(tenantId, "Very different?", "Answer 2");
        entry2.setEmbedding(Embedding.ofUnsafe(dissimilar), "test-model");
        repository.save(entry2);

        // When: searching with restrictive maxDistance (only very similar)
        String queryEmbedding = Embedding.ofUnsafe(queryVector).toPgVectorString();
        List<SemanticSearchResult> results = repository.findBySemanticSimilarity(
            tenantAId,
            queryEmbedding,
            0.5, // restrictive max distance (similarity ~0.75)
            10
        );

        // Then: only very similar entry is returned
        assertThat(results).hasSize(1);
        UUID resultId = results.getFirst().getId();
        assertThat(resultId).isEqualTo(entry1.getId());
    }

    @Test
    void shouldRespectTenantIsolation() {
        // Given: entries for different tenants
        TenantId tenantA = TenantId.of(tenantAId);
        TenantId tenantB = TenantId.of(tenantBId);
        float[] vector = createNormalizedVector(1.0f, 0.0f, 0.0f);

        KnowledgeEntry entryA = createEntry(tenantA, "Tenant A question?", "Answer A");
        entryA.setEmbedding(Embedding.ofUnsafe(vector), "test-model");
        repository.save(entryA);

        KnowledgeEntry entryB = createEntry(tenantB, "Tenant B question?", "Answer B");
        entryB.setEmbedding(Embedding.ofUnsafe(vector), "test-model");
        repository.save(entryB);

        // When: searching within tenant A
        String queryEmbedding = Embedding.ofUnsafe(vector).toPgVectorString();
        List<SemanticSearchResult> results = repository.findBySemanticSimilarity(
            tenantAId,
            queryEmbedding,
            2.0,
            10
        );

        // Then: only tenant A's entry is returned
        assertThat(results).hasSize(1);
        UUID resultId = results.getFirst().getId();
        assertThat(resultId).isEqualTo(entryA.getId());
    }

    @Test
    void shouldExcludeNullEmbeddings() {
        // Given: entry without embedding
        TenantId tenantId = TenantId.of(tenantAId);
        float[] vector = createNormalizedVector(1.0f, 0.0f, 0.0f);

        KnowledgeEntry withEmbedding = createEntry(tenantId, "Has embedding?", "Answer 1");
        withEmbedding.setEmbedding(Embedding.ofUnsafe(vector), "test-model");
        repository.save(withEmbedding);

        KnowledgeEntry withoutEmbedding = createEntry(tenantId, "No embedding?", "Answer 2");
        // Don't set embedding
        repository.save(withoutEmbedding);

        // When: searching by semantic similarity
        String queryEmbedding = Embedding.ofUnsafe(vector).toPgVectorString();
        List<SemanticSearchResult> results = repository.findBySemanticSimilarity(
            tenantAId,
            queryEmbedding,
            2.0,
            10
        );

        // Then: only entry with embedding is returned
        assertThat(results).hasSize(1);
        UUID resultId = results.getFirst().getId();
        assertThat(resultId).isEqualTo(withEmbedding.getId());
    }

    @Test
    void shouldPerformFullTextSearch() {
        // Given: entries with specific text
        TenantId tenantId = TenantId.of(tenantAId);

        KnowledgeEntry entry1 = createEntry(tenantId, "How do I reset my password?", "Click forgot password");
        repository.save(entry1);

        KnowledgeEntry entry2 = createEntry(tenantId, "What are your business hours?", "9am to 5pm");
        repository.save(entry2);

        // When: searching for "password"
        List<KnowledgeEntry> results = repository.fullTextSearch(
            tenantAId,
            "password",
            10
        );

        // Then: only password-related entry is returned
        assertThat(results).hasSize(1);
        assertThat(results.getFirst().getId()).isEqualTo(entry1.getId());
    }

    @Test
    void shouldPerformSimpleTextSearch() {
        // Given: entries with specific text
        TenantId tenantId = TenantId.of(tenantAId);

        KnowledgeEntry entry1 = createEntry(tenantId, "What is Spring Boot?", "Framework for Java");
        repository.save(entry1);

        KnowledgeEntry entry2 = createEntry(tenantId, "What is React?", "Framework for JavaScript");
        repository.save(entry2);

        // When: searching with ILIKE pattern
        List<KnowledgeEntry> results = repository.simpleTextSearch(
            tenantAId,
            "%Spring%",
            10
        );

        // Then: only Spring-related entry is returned
        assertThat(results).hasSize(1);
        assertThat(results.getFirst().getId()).isEqualTo(entry1.getId());
    }

    @Test
    void shouldFindByCategory() {
        // Given: entries with different categories
        TenantId tenantId = TenantId.of(tenantAId);

        KnowledgeEntry general = createEntry(tenantId, "General question?", "General answer");
        repository.save(general);

        KnowledgeEntry technical = new KnowledgeEntry(
            tenantId,
            "Technical question?",
            "Technical answer",
            KnowledgeCategory.of("TECHNICAL")
        );
        repository.save(technical);

        // When: searching by category
        List<KnowledgeEntry> results = repository.findByTenantIdAndCategoryAndIsActiveTrue(
            tenantAId,
            "GENERAL"
        );

        // Then: only general category entry is returned
        assertThat(results).hasSize(1);
        assertThat(results.getFirst().getId()).isEqualTo(general.getId());
    }

    @Test
    void shouldExcludeInactiveEntries() {
        // Given: active and inactive entries
        TenantId tenantId = TenantId.of(tenantAId);
        float[] vector = createNormalizedVector(1.0f, 0.0f, 0.0f);

        KnowledgeEntry active = createEntry(tenantId, "Active entry?", "Active answer");
        active.setEmbedding(Embedding.ofUnsafe(vector), "test-model");
        repository.save(active);

        KnowledgeEntry inactive = createEntry(tenantId, "Inactive entry?", "Inactive answer");
        inactive.setEmbedding(Embedding.ofUnsafe(vector), "test-model");
        inactive.deactivate();
        repository.save(inactive);

        // When: searching (only active entries should be returned)
        String queryEmbedding = Embedding.ofUnsafe(vector).toPgVectorString();
        List<SemanticSearchResult> results = repository.findBySemanticSimilarity(
            tenantAId,
            queryEmbedding,
            2.0,
            10
        );

        // Then: only active entry is returned
        assertThat(results).hasSize(1);
        UUID resultId = results.getFirst().getId();
        assertThat(resultId).isEqualTo(active.getId());
    }

    // Helper methods

    private KnowledgeEntry createEntry(TenantId tenantId, String question, String answer) {
        return new KnowledgeEntry(
            tenantId,
            question,
            answer,
            KnowledgeCategory.general()
        );
    }

    private float[] createNormalizedVector(float x, float y, float z) {
        // Create a 1536-dimensional vector with mostly zeros
        // First 3 dimensions are set to x, y, z
        float[] vector = new float[1536];
        vector[0] = x;
        vector[1] = y;
        vector[2] = z;

        // Normalize the vector
        float norm = 0.0f;
        for (float v : vector) {
            norm += v * v;
        }
        norm = (float) Math.sqrt(norm);

        if (norm > 0) {
            for (int i = 0; i < vector.length; i++) {
                vector[i] /= norm;
            }
        }

        return vector;
    }
}
