package com.worksphere.secretary.knowledge.infrastructure.openai;

import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.knowledge.domain.Embedding;
import com.worksphere.secretary.knowledge.domain.EmbeddingService;
import com.worksphere.secretary.knowledge.domain.EmbeddingType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * OpenAI implementation of EmbeddingService.
 * <p>
 * Uses OpenAI's embeddings API to generate vector embeddings for text.
 * Supports text-embedding-3-small (1536 dims) and text-embedding-3-large (3072 dims).
 * Active when embedding.provider=OPENAI (default).
 */
@Service
@ConditionalOnProperty(name = "embedding.provider", havingValue = "OPENAI", matchIfMissing = true)
public class OpenAIEmbeddingService implements EmbeddingService {

    private static final Logger logger = LoggerFactory.getLogger(OpenAIEmbeddingService.class);
    private static final String OPENAI_EMBEDDINGS_URL = "https://api.openai.com/v1/embeddings";
    private static final Map<String, Integer> MODEL_DIMENSIONS = Map.of(
            "text-embedding-3-small", 1536,
            "text-embedding-3-large", 3072,
            "text-embedding-ada-002", 1536
    );

    private final RestTemplate restTemplate;
    private final OpenAIProperties properties;
    private final OpenAICircuitBreaker circuitBreaker;

    public OpenAIEmbeddingService(
            @Qualifier("openAIRestTemplate") RestTemplate restTemplate,
            OpenAIProperties properties,
            OpenAICircuitBreaker circuitBreaker
    ) {
        this.restTemplate = Objects.requireNonNull(restTemplate, "RestTemplate cannot be null");
        this.properties = Objects.requireNonNull(properties, "OpenAIProperties cannot be null");
        this.circuitBreaker = Objects.requireNonNull(circuitBreaker, "OpenAICircuitBreaker cannot be null");

        logger.info("Initialized OpenAIEmbeddingService with model: {}", properties.getEmbeddingModel());
    }

    /**
     * Generates a vector embedding for the given text.
     *
     * <p><strong>Note:</strong> OpenAI embeddings are symmetric — the same vector space is used
     * for both queries and documents. The {@code type} parameter is accepted for interface
     * compatibility but is ignored; it has no effect on the returned embedding.
     */
    @Override
    public Result<Embedding> generateEmbedding(String text, EmbeddingType type) {
        return generateEmbeddingInternal(text);
    }

    /**
     * Generates vector embeddings for the given texts.
     *
     * <p><strong>Note:</strong> OpenAI embeddings are symmetric — the same vector space is used
     * for both queries and documents. The {@code type} parameter is accepted for interface
     * compatibility but is ignored; it has no effect on the returned embeddings.
     */
    @Override
    public Result<Embedding[]> generateEmbeddings(String[] texts, EmbeddingType type) {
        return generateEmbeddingsInternal(texts);
    }

    private Result<Embedding> generateEmbeddingInternal(String text) {
        if (text == null || text.isBlank()) {
            return Result.failure("Text cannot be null or empty");
        }

        if (!circuitBreaker.allowRequest(OpenAICircuitBreaker.OperationType.EMBED)) {
            logger.warn("OpenAI embedding request blocked: circuit is OPEN");
            return Result.failure("OpenAI embedding service unavailable (circuit open)");
        }

        logger.debug("Generating embedding for text (length: {})", text.length());

        try {
            // Prepare request
            Map<String, Object> requestBody = Map.of(
                    "input", text,
                    "model", properties.getEmbeddingModel()
            );

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(properties.getApiKey());

            HttpEntity<Map<String, Object>> request = new HttpEntity<>(requestBody, headers);

            // Call OpenAI API
            ResponseEntity<OpenAIEmbeddingResponse> response = restTemplate.exchange(
                    OPENAI_EMBEDDINGS_URL,
                    HttpMethod.POST,
                    request,
                    OpenAIEmbeddingResponse.class
            );

            if (response.getBody() == null || response.getBody().data() == null || response.getBody().data().isEmpty()) {
                logger.error("Empty response from OpenAI embeddings API");
                circuitBreaker.recordFailure(OpenAICircuitBreaker.OperationType.EMBED);
                return Result.failure("Empty response from OpenAI API");
            }

            // Extract embedding vector
            float[] vector = response.getBody().data().getFirst().embedding();
            Embedding embedding = Embedding.of(vector);

            circuitBreaker.recordSuccess(OpenAICircuitBreaker.OperationType.EMBED);
            logger.debug("Successfully generated embedding with {} dimensions", embedding.getDimensions());
            return Result.success(embedding);

        } catch (RestClientException e) {
            logger.error("Failed to call OpenAI embeddings API: {}", e.getMessage(), e);
            circuitBreaker.recordFailure(OpenAICircuitBreaker.OperationType.EMBED);
            return Result.failure("Failed to generate embedding: " + e.getMessage());
        } catch (Exception e) {
            logger.error("Unexpected error generating embedding: {}", e.getMessage(), e);
            circuitBreaker.recordFailure(OpenAICircuitBreaker.OperationType.EMBED);
            return Result.failure("Unexpected error: " + e.getMessage());
        }
    }

    private Result<Embedding[]> generateEmbeddingsInternal(String[] texts) {
        if (texts == null || texts.length == 0) {
            return Result.failure("Texts array cannot be null or empty");
        }

        if (!circuitBreaker.allowRequest(OpenAICircuitBreaker.OperationType.EMBED)) {
            logger.warn("OpenAI batch embedding request blocked: circuit is OPEN");
            return Result.failure("OpenAI embedding service unavailable (circuit open)");
        }

        logger.debug("Generating embeddings for {} texts", texts.length);

        try {
            // Prepare request
            Map<String, Object> requestBody = Map.of(
                    "input", List.of(texts),
                    "model", properties.getEmbeddingModel()
            );

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(properties.getApiKey());

            HttpEntity<Map<String, Object>> request = new HttpEntity<>(requestBody, headers);

            // Call OpenAI API
            ResponseEntity<OpenAIEmbeddingResponse> response = restTemplate.exchange(
                    OPENAI_EMBEDDINGS_URL,
                    HttpMethod.POST,
                    request,
                    OpenAIEmbeddingResponse.class
            );

            if (response.getBody() == null || response.getBody().data() == null) {
                logger.error("Empty response from OpenAI embeddings API");
                circuitBreaker.recordFailure(OpenAICircuitBreaker.OperationType.EMBED);
                return Result.failure("Empty response from OpenAI API");
            }

            // Extract embedding vectors
            List<OpenAIEmbeddingResponse.EmbeddingData> dataList = response.getBody().data();
            Embedding[] embeddings = new Embedding[dataList.size()];

            for (int i = 0; i < dataList.size(); i++) {
                float[] vector = dataList.get(i).embedding();
                embeddings[i] = Embedding.of(vector);
            }

            circuitBreaker.recordSuccess(OpenAICircuitBreaker.OperationType.EMBED);
            logger.debug("Successfully generated {} embeddings", embeddings.length);
            return Result.success(embeddings);

        } catch (RestClientException e) {
            logger.error("Failed to call OpenAI embeddings API: {}", e.getMessage(), e);
            circuitBreaker.recordFailure(OpenAICircuitBreaker.OperationType.EMBED);
            return Result.failure("Failed to generate embeddings: " + e.getMessage());
        } catch (Exception e) {
            logger.error("Unexpected error generating embeddings: {}", e.getMessage(), e);
            circuitBreaker.recordFailure(OpenAICircuitBreaker.OperationType.EMBED);
            return Result.failure("Unexpected error: " + e.getMessage());
        }
    }

    @Override
    public int getEmbeddingDimensions() {
        String model = properties.getEmbeddingModel();
        Integer dimensions = MODEL_DIMENSIONS.get(model);
        if (dimensions == null) {
            throw new IllegalArgumentException(
                    "Unknown OpenAI embedding model: '" + model + "'. Known models: " + MODEL_DIMENSIONS.keySet()
            );
        }
        return dimensions;
    }

    @Override
    public String getModelName() {
        return properties.getEmbeddingModel();
    }

    /**
     * Response DTO for OpenAI embeddings API.
     */
    record OpenAIEmbeddingResponse(
            String object,
            List<EmbeddingData> data,
            String model,
            Usage usage
    ) {
        record EmbeddingData(
                String object,
                int index,
                float[] embedding
        ) {
        }

        record Usage(
                int prompt_tokens,
                int total_tokens
        ) {
        }
    }
}
