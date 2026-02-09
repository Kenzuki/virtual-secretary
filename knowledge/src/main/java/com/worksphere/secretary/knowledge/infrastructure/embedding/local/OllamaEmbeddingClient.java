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
import java.util.List;

/**
 * HTTP client for Ollama embeddings API.
 * Handles communication with Ollama server for embedding generation.
 */
@Component
public class OllamaEmbeddingClient {

    private static final Logger log = LoggerFactory.getLogger(OllamaEmbeddingClient.class);
    private static final String EMBEDDING_ENDPOINT = "/api/embeddings";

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
     * Generate embeddings for multiple texts.
     * Note: Ollama API processes one text at a time, so this calls the API sequentially.
     *
     * @param texts Input texts to embed
     * @return List of embedding vectors
     * @throws RestClientException if any Ollama API call fails
     */
    public List<float[]> generateEmbeddings(String[] texts) throws RestClientException {
        log.debug("Generating embeddings for {} texts", texts.length);

        List<float[]> embeddings = new ArrayList<>();

        for (String text : texts) {
            float[] embedding = generateEmbedding(text);
            embeddings.add(embedding);
        }

        log.debug("Successfully generated {} embeddings", embeddings.size());
        return embeddings;
    }

    /**
     * Ollama embedding request format.
     */
    private record EmbeddingRequest(
            String model,
            String prompt
    ) {}

    /**
     * Ollama embedding response format.
     */
    private record EmbeddingResponse(
            @JsonProperty("embedding") float[] embedding
    ) {}
}
