package com.worksphere.secretary.knowledge.application;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.knowledge.domain.Embedding;
import com.worksphere.secretary.knowledge.domain.KnowledgeCategory;
import com.worksphere.secretary.knowledge.domain.KnowledgeEntry;
import com.worksphere.secretary.knowledge.domain.KnowledgeSearchService.KnowledgeSearchResult;
import com.worksphere.secretary.knowledge.infrastructure.persistence.KnowledgeRepository;
import com.worksphere.secretary.knowledge.infrastructure.persistence.SemanticSearchResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.Mockito.*;

/**
 * Unit tests for KnowledgeSearchServiceImpl.
 * Tests business logic with mocked repository.
 */
@ExtendWith(MockitoExtension.class)
class KnowledgeSearchServiceImplTest {

    @Mock
    private KnowledgeRepository repository;

    private KnowledgeSearchServiceImpl service;

    private TenantId tenantId;
    private UUID tenantUuid;

    @BeforeEach
    void setUp() {
        service = new KnowledgeSearchServiceImpl(repository);
        tenantUuid = UUID.randomUUID();
        tenantId = TenantId.of(tenantUuid);
    }

    @Test
    void shouldConvertDistanceToSimilarity_Correctly() {
        // Given: repository returns distance 0.0 (identical vectors)
        KnowledgeEntry entry = createEntry(tenantId, "Question?", "Answer");
        SemanticSearchResult identicalResult = mockResult(entry.getId(), 0.0);

        when(repository.findBySemanticSimilarity(any(), anyString(), anyDouble(), anyInt()))
            .thenReturn(List.of(identicalResult));

        when(repository.findAllById(anyIterable())).thenReturn(List.of(entry));

        // When: semantic search
        Embedding queryEmbedding = createTestEmbedding();
        List<KnowledgeSearchResult> results = service.semanticSearch(
            tenantId,
            queryEmbedding,
            10,
            0.5
        );

        // Then: similarity should be 1.0
        assertThat(results).hasSize(1);
        assertThat(results.getFirst().similarityScore()).isCloseTo(1.0, org.assertj.core.api.Assertions.within(0.001));
    }

    @Test
    void shouldConvertDistanceToSimilarity_OppositeVectors() {
        // Given: repository returns distance 2.0 (opposite vectors)
        KnowledgeEntry entry = createEntry(tenantId, "Question?", "Answer");
        SemanticSearchResult oppositeResult = mockResult(entry.getId(), 2.0);

        when(repository.findBySemanticSimilarity(any(), anyString(), anyDouble(), anyInt()))
            .thenReturn(List.of(oppositeResult));

        when(repository.findAllById(anyIterable())).thenReturn(List.of(entry));

        // When: semantic search
        Embedding queryEmbedding = createTestEmbedding();
        List<KnowledgeSearchResult> results = service.semanticSearch(
            tenantId,
            queryEmbedding,
            10,
            0.0 // Accept any similarity
        );

        // Then: similarity should be 0.0 (2.0 distance = 0.0 similarity)
        assertThat(results).hasSize(1);
        assertThat(results.getFirst().similarityScore()).isCloseTo(0.0, org.assertj.core.api.Assertions.within(0.001));
    }

    @Test
    void shouldConvertSimilarityThresholdToMaxDistance() {
        // Given: similarity threshold 0.7
        double similarityThreshold = 0.7;
        Embedding queryEmbedding = createTestEmbedding();

        when(repository.findBySemanticSimilarity(any(), anyString(), anyDouble(), anyInt()))
            .thenReturn(java.util.Collections.emptyList());

        // When: semantic search
        service.semanticSearch(tenantId, queryEmbedding, 10, similarityThreshold);

        // Then: max distance should be 2 * (1 - 0.7) = 0.6
        double expectedMaxDistance = 2.0 * (1.0 - similarityThreshold);
        verify(repository).findBySemanticSimilarity(
            eq(tenantUuid),
            anyString(),
            eq(expectedMaxDistance),
            eq(10)
        );
    }

    @Test
    void shouldValidateSemanticSearchParameters() {
        // Null embedding
        assertThatThrownBy(() ->
            service.semanticSearch(tenantId, null, 10, 0.5)
        ).isInstanceOf(IllegalArgumentException.class)
         .hasMessageContaining("embedding cannot be null");

        // Invalid max results
        assertThatThrownBy(() ->
            service.semanticSearch(tenantId, createTestEmbedding(), 0, 0.5)
        ).isInstanceOf(IllegalArgumentException.class)
         .hasMessageContaining("must be positive");

        assertThatThrownBy(() ->
            service.semanticSearch(tenantId, createTestEmbedding(), -1, 0.5)
        ).isInstanceOf(IllegalArgumentException.class)
         .hasMessageContaining("must be positive");

        // Invalid similarity threshold
        assertThatThrownBy(() ->
            service.semanticSearch(tenantId, createTestEmbedding(), 10, -0.1)
        ).isInstanceOf(IllegalArgumentException.class)
         .hasMessageContaining("between 0.0 and 1.0");

        assertThatThrownBy(() ->
            service.semanticSearch(tenantId, createTestEmbedding(), 10, 1.1)
        ).isInstanceOf(IllegalArgumentException.class)
         .hasMessageContaining("between 0.0 and 1.0");
    }

    @Test
    void shouldSearchByCategory() {
        // Given: entries in category
        KnowledgeCategory category = KnowledgeCategory.general();
        KnowledgeEntry entry1 = createEntry(tenantId, "Question 1?", "Answer 1");
        KnowledgeEntry entry2 = createEntry(tenantId, "Question 2?", "Answer 2");

        when(repository.findByTenantIdAndCategoryAndIsActiveTrue(tenantUuid, category.value()))
            .thenReturn(List.of(entry1, entry2));

        // When: search by category
        List<KnowledgeEntry> results = service.searchByCategory(tenantId, category);

        // Then: both entries returned
        assertThat(results).hasSize(2);
        assertThat(results).contains(entry1, entry2);
    }

    @Test
    void shouldValidateSearchByCategoryParameters() {
        assertThatThrownBy(() ->
            service.searchByCategory(tenantId, null)
        ).isInstanceOf(IllegalArgumentException.class)
         .hasMessageContaining("Category cannot be null");
    }

    @Test
    void shouldTryFullTextSearchFirst() {
        // Given: FTS returns results
        KnowledgeEntry entry = createEntry(tenantId, "Question?", "Answer");
        when(repository.fullTextSearch(tenantUuid, "query", 10))
            .thenReturn(List.of(entry));

        // When: text search
        List<KnowledgeEntry> results = service.textSearch(tenantId, "query", 10);

        // Then: FTS is used, ILIKE is not called
        assertThat(results).hasSize(1);
        verify(repository).fullTextSearch(tenantUuid, "query", 10);
        verify(repository, never()).simpleTextSearch(any(), any(), anyInt());
    }

    @Test
    void shouldFallbackToILIKE_WhenFTSFails() {
        // Given: FTS throws exception
        KnowledgeEntry entry = createEntry(tenantId, "Question?", "Answer");
        when(repository.fullTextSearch(tenantUuid, "query", 10))
            .thenThrow(new RuntimeException("FTS syntax error"));
        when(repository.simpleTextSearch(tenantUuid, "%query%", 10))
            .thenReturn(List.of(entry));

        // When: text search
        List<KnowledgeEntry> results = service.textSearch(tenantId, "query", 10);

        // Then: ILIKE fallback is used
        assertThat(results).hasSize(1);
        verify(repository).fullTextSearch(tenantUuid, "query", 10);
        verify(repository).simpleTextSearch(tenantUuid, "%query%", 10);
    }

    @Test
    void shouldFallbackToILIKE_WhenFTSReturnsEmpty() {
        // Given: FTS returns empty, ILIKE also returns empty
        createEntry(tenantId, "Question?", "Answer");
        when(repository.fullTextSearch(tenantUuid, "query", 10))
            .thenReturn(List.of());
        when(repository.simpleTextSearch(tenantUuid, "%query%", 10))
            .thenReturn(List.of());

        // When: text search
        List<KnowledgeEntry> results = service.textSearch(tenantId, "query", 10);

        // Then: fallback to ILIKE is attempted (to maximize chances of finding results)
        assertThat(results).isEmpty();
        verify(repository).fullTextSearch(tenantUuid, "query", 10);
        verify(repository).simpleTextSearch(tenantUuid, "%query%", 10);
    }

    @Test
    void shouldValidateTextSearchParameters() {
        // Null search text
        assertThatThrownBy(() ->
            service.textSearch(tenantId, null, 10)
        ).isInstanceOf(IllegalArgumentException.class)
         .hasMessageContaining("cannot be null or blank");

        // Blank search text
        assertThatThrownBy(() ->
            service.textSearch(tenantId, "   ", 10)
        ).isInstanceOf(IllegalArgumentException.class)
         .hasMessageContaining("cannot be null or blank");

        // Invalid max results
        assertThatThrownBy(() ->
            service.textSearch(tenantId, "query", 0)
        ).isInstanceOf(IllegalArgumentException.class)
         .hasMessageContaining("must be positive");
    }

    @Test
    void shouldFindSimilarEntries_ExcludingOriginal() {
        // Given: entry with embedding
        KnowledgeEntry originalEntry = createEntry(tenantId, "Original question?", "Original answer");
        originalEntry.setEmbedding(createTestEmbedding(), "test-model");

        KnowledgeEntry similar1 = createEntry(tenantId, "Similar question 1?", "Similar answer 1");
        KnowledgeEntry similar2 = createEntry(tenantId, "Similar question 2?", "Similar answer 2");

        // Mock repository to return similar entries using actual entry IDs
        SemanticSearchResult r1 = mockResult(similar1.getId(), 0.1);
        SemanticSearchResult r2 = mockResult(similar2.getId(), 0.2);
        when(repository.findBySemanticSimilarity(any(), anyString(), anyDouble(), anyInt()))
            .thenReturn(List.of(r1, r2));

        when(repository.findAllById(anyIterable())).thenReturn(List.of(similar1, similar2));

        // When: find similar entries
        List<KnowledgeSearchResult> results = service.findSimilarEntries(
            tenantId,
            originalEntry,
            0.5
        );

        // Then: similar entries are returned
        assertThat(results).hasSize(2);
        assertThat(results).extracting(KnowledgeSearchResult::entry)
            .containsExactly(similar1, similar2);
    }

    @Test
    void shouldReturnEmpty_WhenEntryHasNoEmbedding() {
        // Given: entry without embedding
        KnowledgeEntry entry = createEntry(tenantId, "Question?", "Answer");
        // Don't set embedding

        // When: find similar entries
        List<KnowledgeSearchResult> results = service.findSimilarEntries(
            tenantId,
            entry,
            0.5
        );

        // Then: empty list is returned
        assertThat(results).isEmpty();
        verify(repository, never()).findBySemanticSimilarity(any(), any(), anyDouble(), anyInt());
    }

    @Test
    void shouldValidateFindSimilarEntriesParameters() {
        assertThatThrownBy(() ->
            service.findSimilarEntries(tenantId, null, 0.5)
        ).isInstanceOf(IllegalArgumentException.class)
         .hasMessageContaining("Entry cannot be null");
    }

    @Test
    void shouldClampSimilarityScore_ToValidRange() {
        // Given: repository returns distance slightly outside expected range due to floating point
        KnowledgeEntry entry = createEntry(tenantId, "Question?", "Answer");

        // Distance slightly negative (floating point error)
        SemanticSearchResult negativeDistResult = mockResult(entry.getId(), -0.001);
        when(repository.findBySemanticSimilarity(any(), anyString(), anyDouble(), anyInt()))
            .thenReturn(List.of(negativeDistResult));

        when(repository.findAllById(anyIterable())).thenReturn(List.of(entry));

        // When: semantic search
        List<KnowledgeSearchResult> results = service.semanticSearch(
            tenantId,
            createTestEmbedding(),
            10,
            0.0
        );

        // Then: similarity is clamped to 1.0
        assertThat(results).hasSize(1);
        assertThat(results.getFirst().similarityScore()).isBetween(0.0, 1.0);
    }

    @Test
    void shouldEscapePercentWildcard_BeforeILIKEPattern() {
        // Given: FTS throws (forces ILIKE fallback), user input contains bare %
        when(repository.fullTextSearch(eq(tenantUuid), eq("%"), anyInt()))
                .thenThrow(new RuntimeException("FTS syntax error"));
        when(repository.simpleTextSearch(eq(tenantUuid), anyString(), anyInt()))
                .thenReturn(List.of());

        // When: text search with percent wildcard
        service.textSearch(tenantId, "%", 10);

        // Then: ILIKE receives escaped pattern — bare % becomes \%, wrapped in %..%
        verify(repository).simpleTextSearch(tenantUuid, "%\\%%", 10);
    }

    @Test
    void shouldEscapeUnderscoreWildcard_BeforeILIKEPattern() {
        // Given: FTS throws (forces ILIKE fallback), user input contains _
        when(repository.fullTextSearch(eq(tenantUuid), eq("hello_world"), anyInt()))
                .thenThrow(new RuntimeException("FTS syntax error"));
        when(repository.simpleTextSearch(eq(tenantUuid), anyString(), anyInt()))
                .thenReturn(List.of());

        // When: text search with underscore in query
        service.textSearch(tenantId, "hello_world", 10);

        // Then: ILIKE receives escaped pattern — _ becomes \_, wrapped in %..%
        verify(repository).simpleTextSearch(tenantUuid, "%hello\\_world%", 10);
    }

    // Helper methods

    private SemanticSearchResult mockResult(UUID id, double distance) {
        SemanticSearchResult result = mock(SemanticSearchResult.class);
        when(result.getId()).thenReturn(id);
        when(result.getDistance()).thenReturn(distance);
        return result;
    }

    private KnowledgeEntry createEntry(TenantId tenantId, String question, String answer) {
        return new KnowledgeEntry(
            tenantId,
            question,
            answer,
            KnowledgeCategory.general()
        );
    }

    private Embedding createTestEmbedding() {
        float[] vector = new float[1536];
        Arrays.fill(vector, 0.1f);
        // Normalize
        float norm = (float) Math.sqrt(1536 * 0.1f * 0.1f);
        for (int i = 0; i < vector.length; i++) {
            vector[i] /= norm;
        }
        return Embedding.ofUnsafe(vector);
    }

}