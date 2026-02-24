package com.worksphere.secretary.knowledge.infrastructure.embedding.local;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * HTTP client for Ollama embeddings API.
 * Handles communication with Ollama server for embedding generation.
 */
@Component
public class OllamaEmbeddingClient {

    private static final Logger log = LoggerFactory.getLogger(OllamaEmbeddingClient.class);
    private static final String EMBEDDING_ENDPOINT = "/api/embeddings";
    private static final String BATCH_EMBEDDING_ENDPOINT = "/api/embed";

    private final RestTemplate restTemplate;
    private final LocalEmbeddingProperties properties;

    public OllamaEmbeddingClient(RestTemplate ollamaRestTemplate, LocalEmbeddingProperties properties) {
        this.restTemplate = ollamaRestTemplate;
        this.properties = properties;
    }

    /**
     * Generate embedding for a single text.
     *
     * @param text Input text to embed
     * @return Embedding vector as float array
     * @throws RestClientException if Ollama API call fails
     */
    public float[] generateEmbedding(String text) throws RestClientException {
        log.debug("Generating embedding for text of length: {}", text.length());

        String url = properties.getApiUrl() + EMBEDDING_ENDPOINT;
        EmbeddingRequest request = new EmbeddingRequest(properties.getModelName(), text);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity<EmbeddingRequest> entity = new HttpEntity<>(request, headers);

        try {
            EmbeddingResponse response = restTemplate.postForObject(url, entity, EmbeddingResponse.class);

            if (response == null || response.embedding() == null) {
                throw new RestClientException("Empty response from Ollama API");
            }

            log.debug("Successfully generated embedding with {} dimensions", response.embedding().length);
            return response.embedding();

        } catch (RestClientException e) {
            log.error("Failed to generate embedding from Ollama: {}", e.getMessage());
            throw e;
        }
    }

    /**
     * Generate embeddings for multiple texts using a single HTTP call.
     * Requires Ollama v0.3.0+ (POST /api/embed with array input).
     * Falls back to sequential calls if the batch endpoint is unavailable.
     *
     * @param texts Input texts to embed
     * @return List of embedding vectors
     * @throws RestClientException if the API call fails and fallback also fails
     */
    public List<float[]> generateEmbeddings(String[] texts) throws RestClientException {
        log.debug("Generating embeddings for {} texts via batch endpoint", texts.length);

        String url = properties.getApiUrl() + BATCH_EMBEDDING_ENDPOINT;
        BatchEmbeddingRequest request = new BatchEmbeddingRequest(
                properties.getModelName(), Arrays.asList(texts));

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<BatchEmbeddingRequest> entity = new HttpEntity<>(request, headers);

        try {
            BatchEmbeddingResponse response = restTemplate.postForObject(
                    url, entity, BatchEmbeddingResponse.class);

            if (response == null || response.embeddings() == null || response.embeddings().isEmpty()) {
                throw new RestClientException("Empty batch response from Ollama API");
            }

            log.debug("Successfully generated {} embeddings via batch endpoint", response.embeddings().size());
            return response.embeddings();

        } catch (RestClientException e) {
            log.warn("Batch endpoint unavailable (requires Ollama v0.3.0+), falling back to sequential: {}",
                    e.getMessage());
            return generateEmbeddingsSequentially(texts);
        }
    }

    private List<float[]> generateEmbeddingsSequentially(String[] texts) {
        List<float[]> embeddings = new ArrayList<>();
        for (String text : texts) {
            embeddings.add(generateEmbedding(text));
        }
        log.debug("Successfully generated {} embeddings (sequential fallback)", embeddings.size());
        return embeddings;
    }

    // POST /api/embeddings  — single text
    private record EmbeddingRequest(String model, String prompt) {}

    private record EmbeddingResponse(@JsonProperty("embedding") float[] embedding) {}

    // POST /api/embed  — Ollama v0.3.0+, array input (package-private for testability)
    record BatchEmbeddingRequest(String model, List<String> input) {}

    record BatchEmbeddingResponse(
            @JsonProperty("embeddings") List<float[]> embeddings
    ) {}
}
