package com.worksphere.secretary.knowledge.domain;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.exception.ValidationException;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class KnowledgeEntryTest {

    private static final TenantId TENANT_ID = TenantId.generate();

    @Test
    void shouldCreateKnowledgeEntryWithValidData() {
        // Given
        String question = "What are your business hours?";
        String answer = "We are open Monday to Friday, 9 AM to 5 PM.";
        KnowledgeCategory category = KnowledgeCategory.general();

        // When
        KnowledgeEntry entry = new KnowledgeEntry(TENANT_ID, question, answer, category);

        // Then
        assertNotNull(entry);
        assertEquals(question, entry.getQuestion());
        assertEquals(answer, entry.getAnswer());
        assertEquals(category, entry.getCategory());
        assertEquals(TENANT_ID, entry.getTenantId());
        assertTrue(entry.isActive());
        assertNotNull(entry.getId());
        assertNotNull(entry.getCreatedAt());
        assertNotNull(entry.getUpdatedAt());
    }

    @Test
    void shouldThrowExceptionForBlankQuestion() {
        assertThrows(ValidationException.class, () ->
            new KnowledgeEntry(TENANT_ID, "   ", "Some answer", KnowledgeCategory.general())
        );
    }

    @Test
    void shouldThrowExceptionForTooShortQuestion() {
        assertThrows(ValidationException.class, () ->
            new KnowledgeEntry(TENANT_ID, "Hi?", "Some answer", KnowledgeCategory.general())
        );
    }

    @Test
    void shouldThrowExceptionForTooLongQuestion() {
        String longQuestion = "Q".repeat(1001);
        assertThrows(ValidationException.class, () ->
            new KnowledgeEntry(TENANT_ID, longQuestion, "Some answer", KnowledgeCategory.general())
        );
    }

    @Test
    void shouldThrowExceptionForBlankAnswer() {
        assertThrows(ValidationException.class, () ->
            new KnowledgeEntry(TENANT_ID, "Valid question?", "   ", KnowledgeCategory.general())
        );
    }

    @Test
    void shouldThrowExceptionForTooShortAnswer() {
        assertThrows(ValidationException.class, () ->
            new KnowledgeEntry(TENANT_ID, "Valid question?", "Yes", KnowledgeCategory.general())
        );
    }

    @Test
    void shouldThrowExceptionForTooLongAnswer() {
        String longAnswer = "A".repeat(5001);
        assertThrows(ValidationException.class, () ->
            new KnowledgeEntry(TENANT_ID, "Valid question?", longAnswer, KnowledgeCategory.general())
        );
    }

    @Test
    void shouldUpdateQuestion() {
        // Given
        KnowledgeEntry entry = createValidEntry();
        String newQuestion = "What are the new business hours?";

        // When
        entry.updateQuestion(newQuestion);

        // Then
        assertEquals(newQuestion, entry.getQuestion());
    }

    @Test
    void shouldUpdateAnswer() {
        // Given
        KnowledgeEntry entry = createValidEntry();
        String newAnswer = "We are now open 24/7 for your convenience.";

        // When
        entry.updateAnswer(newAnswer);

        // Then
        assertEquals(newAnswer, entry.getAnswer());
    }

    @Test
    void shouldUpdateCategory() {
        // Given
        KnowledgeEntry entry = createValidEntry();
        KnowledgeCategory newCategory = KnowledgeCategory.of("hours/schedule");

        // When
        entry.updateCategory(newCategory);

        // Then
        assertEquals(newCategory, entry.getCategory());
    }

    @Test
    void shouldSetEmbedding() {
        // Given
        KnowledgeEntry entry = createValidEntry();
        float[] vector = new float[1536];
        Embedding embedding = Embedding.of(vector);

        // When
        entry.setEmbedding(embedding);

        // Then
        assertTrue(entry.hasEmbedding());
        assertNotNull(entry.getEmbedding());
        assertEquals(1536, entry.getEmbedding().getDimensions());
    }

    @Test
    void shouldActivateAndDeactivate() {
        // Given
        KnowledgeEntry entry = createValidEntry();
        assertTrue(entry.isActive());

        // When: deactivate
        entry.deactivate();

        // Then
        assertFalse(entry.isActive());

        // When: activate
        entry.activate();

        // Then
        assertTrue(entry.isActive());
    }

    @Test
    void shouldCalculateSimilarityBetweenEntries() {
        // Given: two entries with identical embeddings
        KnowledgeEntry entry1 = createValidEntry();
        KnowledgeEntry entry2 = createValidEntry();

        float[] vector = new float[1536];
        Arrays.fill(vector, 1.0f);
        Embedding embedding = Embedding.of(vector);

        entry1.setEmbedding(embedding);
        entry2.setEmbedding(embedding);

        // When
        double similarity = entry1.calculateSimilarity(entry2);

        // Then: identical embeddings should have similarity = 1.0
        assertEquals(1.0, similarity, 0.0001);
    }

    @Test
    void shouldThrowExceptionWhenCalculatingSimilarityWithoutEmbedding() {
        // Given
        KnowledgeEntry entry1 = createValidEntry();
        KnowledgeEntry entry2 = createValidEntry();
        // No embeddings set

        // When & Then
        assertThrows(IllegalStateException.class, () ->
            entry1.calculateSimilarity(entry2)
        );
    }

    @Test
    void shouldReturnNullForMissingEmbedding() {
        // Given
        KnowledgeEntry entry = createValidEntry();

        // Then
        assertNull(entry.getEmbedding());
        assertFalse(entry.hasEmbedding());
    }

    private KnowledgeEntry createValidEntry() {
        return new KnowledgeEntry(
            TENANT_ID,
            "What are your business hours?",
            "We are open Monday to Friday, 9 AM to 5 PM.",
            KnowledgeCategory.general()
        );
    }
}