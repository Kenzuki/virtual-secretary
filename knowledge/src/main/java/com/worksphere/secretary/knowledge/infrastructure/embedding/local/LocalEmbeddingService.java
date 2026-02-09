package com.worksphere.secretary.knowledge.infrastructure.embedding.local;

import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.knowledge.domain.Embedding;
import com.worksphere.secretary.knowledge.domain.EmbeddingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

import java.util.Arrays;

/**
 * Local embedding service implementation using Ollama.
 * Active when embedding.provider=LOCAL.
 */
@Service
@ConditionalOnProperty(name = "embedding.provider", havingValue = "LOCAL")
public class LocalEmbeddingService implements EmbeddingService {

    private static final Logger log = LoggerFactory.getLogger(LocalEmbeddingService.class);

    private final OllamaEmbeddingClient client;
    private final LocalEmbeddingProperties properties;

    public LocalEmbeddingService(OllamaEmbeddingClient client, LocalEmbeddingProperties properties) {
        this.client = client;
        this.properties = properties;
        log.info("LocalEmbeddingService initialized with model: {} ({}D)",
                properties.getModelName(), properties.getDimensions());
    }

    @Override
    public Result<Embedding> generateEmbedding(String text) {
        if (text == null || text.isBlank()) {
            return Result.failure("Cannot generate embedding for blank text");
        }

        try {
            log.debug("Generating local embedding for text of length: {}", text.length());

            float[] vector = client.generateEmbedding(text);

            // Validate dimensions match configuration
            if (vector.length != properties.getDimensions()) {
                log.warn("Embedding dimension mismatch: expected {}, got {}",
                        properties.getDimensions(), vector.length);
                return Result.failure("Embedding dimension mismatch: expected " +
                        properties.getDimensions() + ", got " + vector.length);
            }

            log.debug("Successfully generated local embedding with {} dimensions", vector.length);

            try {
                return Result.success(Embedding.of(vector));
            } catch (Exception embeddingError) {
                log.error("Failed to create embedding: {}", embeddingError.getMessage());
                return Result.failure("Failed to create embedding: " + embeddingError.getMessage());
            }

        } catch (RestClientException e) {
            log.error("Failed to generate local embedding: {}", e.getMessage(), e);
            return Result.failure("Failed to generate local embedding: " + e.getMessage());
        } catch (Exception e) {
            log.error("Unexpected error generating local embedding: {}", e.getMessage(), e);
            return Result.failure("Unexpected error: " + e.getMessage());
        }
    }

    @Override
    public Result<Embedding[]> generateEmbeddings(String[] texts) {
        if (texts == null || texts.length == 0) {
            return Result.failure("Cannot generate embeddings for empty text array");
        }

        if (Arrays.stream(texts).anyMatch(text -> text == null || text.isBlank())) {
            return Result.failure("Cannot generate embeddings for blank texts");
        }

        try {
            log.debug("Generating {} local embeddings", texts.length);

            var vectors = client.generateEmbeddings(texts);
            Embedding[] embeddings = new Embedding[vectors.size()];

            for (int i = 0; i < vectors.size(); i++) {
                float[] vector = vectors.get(i);

                // Validate dimensions
                if (vector.length != properties.getDimensions()) {
                    log.warn("Embedding dimension mismatch at index {}: expected {}, got {}",
                            i, properties.getDimensions(), vector.length);
                    return Result.failure("Embedding dimension mismatch at index " + i);
                }

                try {
                    embeddings[i] = Embedding.of(vector);
                } catch (Exception embeddingError) {
                    log.error("Failed to create embedding at index {}: {}", i, embeddingError.getMessage());
                    return Result.failure("Failed to create embedding at index " + i + ": " +
                            embeddingError.getMessage());
                }
            }

            log.debug("Successfully generated {} local embeddings", embeddings.length);
            return Result.success(embeddings);

        } catch (RestClientException e) {
            log.error("Failed to generate local embeddings: {}", e.getMessage(), e);
            return Result.failure("Failed to generate local embeddings: " + e.getMessage());
        } catch (Exception e) {
            log.error("Unexpected error generating local embeddings: {}", e.getMessage(), e);
            return Result.failure("Unexpected error: " + e.getMessage());
        }
    }

    @Override
    public String getModelName() {
        return properties.getModelName();
    }

    @Override
    public int getEmbeddingDimensions() {
        return properties.getDimensions();
    }
}
