package com.worksphere.secretary.knowledge.domain;

import com.worksphere.secretary.domain.core.Result;

/**
 * Domain service for generating text embeddings.
 * <p>
 * Embeddings are vector representations of text that capture semantic meaning,
 * enabling semantic similarity searches. This service abstracts the underlying
 * embedding model (e.g., OpenAI, local models).
 */
public interface EmbeddingService {

    /**
     * Generates an embedding vector for the given text.
     * <p>
     * The embedding can be used for semantic similarity comparisons
     * and vector-based search operations.
     *
     * @param text the text to embed (should not be null or empty)
     * @return Result containing the embedding on success, or error message on failure
     */
    Result<Embedding> generateEmbedding(String text);

    /**
     * Generates embeddings for multiple texts in a batch.
     * <p>
     * Batch generation is more efficient than individual calls when
     * embedding multiple texts at once.
     *
     * @param texts array of texts to embed
     * @return Result containing array of embeddings on success, or error message on failure
     */
    Result<Embedding[]> generateEmbeddings(String[] texts);

    /**
     * Returns the number of dimensions in the embeddings produced by this service.
     * <p>
     * For example:
     * - OpenAI text-embedding-3-small: 1536 dimensions
     * - OpenAI text-embedding-3-large: 3072 dimensions
     * - Local mxbai-embed-large: 1024 dimensions
     * - Local nomic-embed-text: 768 dimensions
     *
     * @return embedding dimension count
     */
    int getEmbeddingDimensions();

    /**
     * Returns the name of the embedding model being used.
     * <p>
     * For example: "text-embedding-3-small"
     *
     * @return model name
     */
    String getModelName();
}
