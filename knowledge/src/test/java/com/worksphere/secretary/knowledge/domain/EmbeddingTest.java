package com.worksphere.secretary.knowledge.domain;

import com.worksphere.secretary.domain.exception.ValidationException;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class EmbeddingTest {

    @Test
    void shouldCreateEmbeddingWithValidDimensions() {
        // Given: a valid 1536-dimension vector (OpenAI ada-002)
        float[] vector = new float[1536];
        for (int i = 0; i < vector.length; i++) {
            vector[i] = (float) (Math.random() * 2 - 1); // Random values [-1, 1]
        }

        // When
        Embedding embedding = Embedding.of(vector);

        // Then
        assertNotNull(embedding);
        assertEquals(1536, embedding.getDimensions());
    }

    @Test
    void shouldCreateEmbeddingWith3072Dimensions() {
        // Given: a valid 3072-dimension vector (OpenAI 3-large)
        float[] vector = new float[3072];

        // When
        Embedding embedding = Embedding.of(vector);

        // Then
        assertEquals(3072, embedding.getDimensions());
    }

    @Test
    void shouldThrowExceptionForInvalidDimensions() {
        // Given: invalid dimension count
        float[] vector = new float[512];

        // When & Then
        assertThrows(ValidationException.class, () -> Embedding.of(vector));
    }

    @Test
    void shouldThrowExceptionForNullVector() {
        assertThrows(ValidationException.class, () -> Embedding.of(null));
    }

    @Test
    void shouldThrowExceptionForEmptyVector() {
        assertThrows(ValidationException.class, () -> Embedding.of(new float[0]));
    }

    @Test
    void shouldCalculateCosineSimilarity() {
        // Given: two identical embeddings
        float[] vector = new float[1536];
        Arrays.fill(vector, 1.0f);
        Embedding embedding1 = Embedding.of(vector);
        Embedding embedding2 = Embedding.of(vector.clone());

        // When
        double similarity = embedding1.cosineSimilarity(embedding2);

        // Then: identical vectors should have similarity = 1.0
        assertEquals(1.0, similarity, 0.0001);
    }

    @Test
    void shouldCalculateZeroSimilarityForOrthogonalVectors() {
        // Given: orthogonal vectors
        float[] vector1 = new float[1536];
        float[] vector2 = new float[1536];

        for (int i = 0; i < 768; i++) {
            vector1[i] = 1.0f;
            vector1[i + 768] = 0.0f;
            vector2[i] = 0.0f;
            vector2[i + 768] = 1.0f;
        }

        Embedding embedding1 = Embedding.of(vector1);
        Embedding embedding2 = Embedding.of(vector2);

        // When
        double similarity = embedding1.cosineSimilarity(embedding2);

        // Then: orthogonal vectors should have similarity ~ 0.0
        assertEquals(0.0, similarity, 0.0001);
    }

    @Test
    void shouldThrowExceptionWhenComparingDifferentDimensions() {
        // Given
        float[] vector1 = new float[1536];
        float[] vector2 = new float[3072];
        Embedding embedding1 = Embedding.of(vector1);
        Embedding embedding2 = Embedding.of(vector2);

        // When & Then
        assertThrows(IllegalArgumentException.class,
            () -> embedding1.cosineSimilarity(embedding2));
    }

    @Test
    void shouldConvertToPgVectorString() {
        // Given
        float[] vector = {0.1f, 0.2f, 0.3f};
        Embedding embedding = Embedding.ofUnsafe(vector);

        // When
        String pgVector = embedding.toPgVectorString();

        // Then
        assertEquals("[0.1,0.2,0.3]", pgVector);
    }

    @Test
    void shouldReturnDefensiveCopy() {
        // Given
        float[] original = new float[1536];
        original[0] = 1.0f;
        Embedding embedding = Embedding.of(original);

        // When: modify returned array
        float[] copy = embedding.toArray();
        copy[0] = 999.0f;

        // Then: original embedding should be unchanged
        assertEquals(1.0f, embedding.toArray()[0]);
    }

    @Test
    void shouldBeImmutable() {
        // Given
        float[] vector = new float[1536];
        vector[0] = 1.0f;
        Embedding embedding = Embedding.of(vector);

        // When: modify original array
        vector[0] = 999.0f;

        // Then: embedding should be unchanged
        assertEquals(1.0f, embedding.toArray()[0]);
    }
}