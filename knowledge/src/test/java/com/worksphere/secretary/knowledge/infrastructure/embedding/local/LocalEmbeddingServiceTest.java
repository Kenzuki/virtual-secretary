package com.worksphere.secretary.knowledge.infrastructure.embedding.local;

import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.knowledge.domain.Embedding;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.RestClientException;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LocalEmbeddingServiceTest {

    @Mock
    private OllamaEmbeddingClient mockClient;

    @Mock
    private LocalEmbeddingProperties mockProperties;

    private LocalEmbeddingService service;

    @BeforeEach
    void setUp() {
        when(mockProperties.getModelName()).thenReturn("mxbai-embed-large");
        when(mockProperties.getDimensions()).thenReturn(1024);
        lenient().when(mockProperties.getMaxTokens()).thenReturn(512);

        // Mock prefix configuration (disabled by default for backward compatibility)
        LocalEmbeddingProperties.PrefixConfiguration prefixConfig =
                new LocalEmbeddingProperties.PrefixConfiguration();
        prefixConfig.setEnabled(false);
        lenient().when(mockProperties.getPrefixes()).thenReturn(prefixConfig);

        service = new LocalEmbeddingService(mockClient, mockProperties);
    }

    @Test
    void shouldGenerateEmbedding_WhenTextValid() {
        // Given
        String text = "What is the refund policy?";
        float[] mockVector = new float[1024];
        Arrays.fill(mockVector, 0.5f);

        when(mockClient.generateEmbedding(text)).thenReturn(mockVector);

        // When
        Result<Embedding> result = service.generateEmbedding(text);

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isPresent();

        Embedding embedding = result.getValue().get();
        assertThat(embedding.getDimensions()).isEqualTo(1024);

        verify(mockClient).generateEmbedding(text);
    }

    @Test
    void shouldReturnFailure_WhenTextIsBlank() {
        // When
        Result<Embedding> result = service.generateEmbedding("");

        // Then
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getError()).isPresent();
        assertThat(result.getError().get()).contains("blank text");
    }

    @Test
    void shouldReturnFailure_WhenClientThrowsException() {
        // Given
        String text = "What is the refund policy?";
        when(mockClient.generateEmbedding(anyString()))
                .thenThrow(new RestClientException("Ollama service unavailable"));

        // When
        Result<Embedding> result = service.generateEmbedding(text);

        // Then
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getError()).isPresent();
        assertThat(result.getError().get()).contains("Failed to generate local embedding");
    }

    @Test
    void shouldReturnFailure_WhenDimensionMismatch() {
        // Given
        String text = "What is the refund policy?";
        float[] wrongSizeVector = new float[768]; // Expected 1024

        when(mockClient.generateEmbedding(text)).thenReturn(wrongSizeVector);

        // When
        Result<Embedding> result = service.generateEmbedding(text);

        // Then
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getError()).isPresent();
        assertThat(result.getError().get()).contains("dimension mismatch");
    }

    @Test
    void shouldGenerateEmbeddings_WhenBatchValid() {
        // Given
        String[] texts = {
                "What is the refund policy?",
                "How to cancel an order?"
        };

        float[] vector1 = new float[1024];
        float[] vector2 = new float[1024];
        Arrays.fill(vector1, 0.5f);
        Arrays.fill(vector2, 0.7f);

        when(mockClient.generateEmbeddings(texts))
                .thenReturn(Arrays.asList(vector1, vector2));

        // When
        Result<Embedding[]> result = service.generateEmbeddings(texts);

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isPresent();

        Embedding[] embeddings = result.getValue().get();
        assertThat(embeddings).hasSize(2);
        assertThat(embeddings[0].getDimensions()).isEqualTo(1024);
        assertThat(embeddings[1].getDimensions()).isEqualTo(1024);

        verify(mockClient).generateEmbeddings(texts);
    }

    @Test
    void shouldReturnFailure_WhenBatchContainsBlankText() {
        // Given
        String[] texts = {"What is the refund policy?", "", "How to cancel?"};

        // When
        Result<Embedding[]> result = service.generateEmbeddings(texts);

        // Then
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getError()).isPresent();
        assertThat(result.getError().get()).contains("blank texts");
    }

    @Test
    void shouldReturnFailure_WhenBatchClientThrowsException() {
        // Given
        String[] texts = {"What is the refund policy?"};
        when(mockClient.generateEmbeddings(texts))
                .thenThrow(new RestClientException("Network error"));

        // When
        Result<Embedding[]> result = service.generateEmbeddings(texts);

        // Then
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getError()).isPresent();
        assertThat(result.getError().get()).contains("Failed to generate local embeddings");
    }

    @Test
    void shouldReturnModelName() {
        // When
        String modelName = service.getModelName();

        // Then
        assertThat(modelName).isEqualTo("mxbai-embed-large");
    }

    @Test
    void shouldReturnEmbeddingDimensions() {
        // When
        int dimensions = service.getEmbeddingDimensions();

        // Then
        assertThat(dimensions).isEqualTo(1024);
    }
}
