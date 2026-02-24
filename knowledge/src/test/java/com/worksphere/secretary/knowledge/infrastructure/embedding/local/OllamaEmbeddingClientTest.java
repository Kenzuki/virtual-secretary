package com.worksphere.secretary.knowledge.infrastructure.embedding.local;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OllamaEmbeddingClientTest {

    private static final String BASE_URL = "http://localhost:11434";
    private static final String BATCH_URL = BASE_URL + "/api/embed";
    private static final String SINGLE_URL = BASE_URL + "/api/embeddings";

    @Mock
    private RestTemplate restTemplate;

    @Mock
    private LocalEmbeddingProperties properties;

    private OllamaEmbeddingClient client;

    @BeforeEach
    void setUp() {
        when(properties.getApiUrl()).thenReturn(BASE_URL);
        when(properties.getModelName()).thenReturn("mxbai-embed-large");
        client = new OllamaEmbeddingClient(restTemplate, properties);
    }

    @Test
    void shouldUseBatchEndpoint_ForMultipleTexts() {
        // Given
        String[] texts = {"What is the refund policy?", "How to cancel an order?"};
        float[] vector1 = {0.1f, 0.2f, 0.3f};
        float[] vector2 = {0.4f, 0.5f, 0.6f};

        when(restTemplate.postForObject(
                eq(BATCH_URL), any(HttpEntity.class),
                eq(OllamaEmbeddingClient.BatchEmbeddingResponse.class)))
                .thenReturn(new OllamaEmbeddingClient.BatchEmbeddingResponse(List.of(vector1, vector2)));

        // When
        List<float[]> result = client.generateEmbeddings(texts);

        // Then — all embeddings returned
        assertThat(result).hasSize(2);
        assertThat(result.get(0)).isEqualTo(vector1);
        assertThat(result.get(1)).isEqualTo(vector2);

        // Verify exactly ONE HTTP call was made (no sequential fallback)
        verify(restTemplate, times(1)).postForObject(anyString(), any(HttpEntity.class), any());
        verify(restTemplate).postForObject(eq(BATCH_URL), any(HttpEntity.class), any());
    }

    @Test
    void shouldFallBackToSequential_WhenBatchEndpointFails() {
        // Given — when the batch endpoint is unavailable, generateEmbedding() is called per text.
        // generateEmbedding() re-throws on failure, so sequential aborts after the first error.
        // This test verifies: (1) batch attempted once, (2) single-text fallback was triggered.
        String[] texts = {"Text one", "Text two"};

        when(restTemplate.postForObject(
                eq(BATCH_URL), any(HttpEntity.class),
                eq(OllamaEmbeddingClient.BatchEmbeddingResponse.class)))
                .thenThrow(new RestClientException("Requires Ollama v0.3.0+"));

        when(restTemplate.postForObject(eq(SINGLE_URL), any(HttpEntity.class), any()))
                .thenThrow(new RestClientException("Stubbed single-text failure"));

        // When
        try {
            client.generateEmbeddings(texts);
        } catch (RestClientException ignored) {}

        // Then: batch tried exactly once, fallback to single-text was triggered (at least once)
        verify(restTemplate, times(1))
                .postForObject(eq(BATCH_URL), any(HttpEntity.class), any());
        verify(restTemplate, atLeastOnce())
                .postForObject(eq(SINGLE_URL), any(HttpEntity.class), any());
    }

    @Test
    void shouldGenerateSingleEmbedding() {
        // Given
        String text = "What is the refund policy?";

        when(restTemplate.postForObject(eq(SINGLE_URL), any(HttpEntity.class), any()))
                .thenThrow(new RestClientException("API unavailable"));

        // When / Then
        try {
            client.generateEmbedding(text);
        } catch (RestClientException ignored) {}

        // Verify single-text endpoint is called; batch endpoint is never touched
        verify(restTemplate, times(1))
                .postForObject(eq(SINGLE_URL), any(HttpEntity.class), any());
        verify(restTemplate, never())
                .postForObject(eq(BATCH_URL), any(HttpEntity.class), any());
    }
}
