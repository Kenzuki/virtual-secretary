package com.worksphere.secretary.knowledge.infrastructure.embedding.local;

import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.knowledge.domain.Embedding;
import com.worksphere.secretary.knowledge.domain.EmbeddingService;
import com.worksphere.secretary.knowledge.domain.EmbeddingType;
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
    public Result<Embedding> generateEmbedding(String text, EmbeddingType type) {
        if (text == null || text.isBlank()) {
            return Result.failure("Cannot generate embedding for blank text");
        }

        // Apply prefix and truncate if needed
        String processedText = applyPrefixAndTruncate(text, type);

        try {
            log.debug("Generating local embedding for text of length: {} (type: {})",
                    processedText.length(), type);

            float[] vector = client.generateEmbedding(processedText);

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
    public Result<Embedding[]> generateEmbeddings(String[] texts, EmbeddingType type) {
        if (texts == null || texts.length == 0) {
            return Result.failure("Cannot generate embeddings for empty text array");
        }

        if (Arrays.stream(texts).anyMatch(text -> text == null || text.isBlank())) {
            return Result.failure("Cannot generate embeddings for blank texts");
        }

        // Apply prefix to all texts
        String[] processedTexts = Arrays.stream(texts)
                .map(text -> applyPrefixAndTruncate(text, type))
                .toArray(String[]::new);

        try {
            log.debug("Generating {} local embeddings (type: {})", texts.length, type);

            var vectors = client.generateEmbeddings(processedTexts);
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

    /**
     * Applies prefix and truncates text if needed based on configuration.
     *
     * @param text the original text
     * @param type the embedding type (query or document)
     * @return processed text with optional prefix, possibly truncated
     */
    private String applyPrefixAndTruncate(String text, EmbeddingType type) {
        LocalEmbeddingProperties.PrefixConfiguration config = properties.getPrefixes();

        // Check if prefixes are enabled
        if (!config.isEnabled()) {
            return text;
        }

        // Get prefix for this model and type
        String prefix = getPrefixForModelAndType(type);

        if (prefix.isEmpty()) {
            return text;
        }

        // Truncate text if needed (before applying prefix)
        String truncated = truncateIfNeeded(text, prefix);

        // Apply prefix
        String result = prefix + truncated;

        if (truncated.length() < text.length()) {
            log.warn("Truncated text from {} to {} characters for model {} to fit token limit",
                    text.length(), truncated.length(), properties.getModelName());
        }

        return result;
    }

    /**
     * Gets the appropriate prefix for the given model and embedding type.
     *
     * @param type the embedding type
     * @return the prefix to use, or empty string if none
     */
    private String getPrefixForModelAndType(EmbeddingType type) {
        String modelName = properties.getModelName();
        LocalEmbeddingProperties.PrefixConfiguration config = properties.getPrefixes();

        // Check for model-specific override
        if (config.getModelOverrides().containsKey(modelName)) {
            LocalEmbeddingProperties.ModelPrefixOverride override =
                    config.getModelOverrides().get(modelName);
            return type == EmbeddingType.QUERY ? override.getQuery() : override.getDocument();
        }

        // Use default prefixes
        return type == EmbeddingType.QUERY ? config.getQuery() : config.getDocument();
    }

    /**
     * Truncates text if it would exceed the token limit when combined with the prefix.
     * Uses a character-type-aware token estimator to handle CJK ideographs and emojis,
     * which consume more tokens per character than ASCII text.
     *
     * @param text the original text
     * @param prefix the prefix to be added
     * @return truncated text that fits within token limits, or empty string if the prefix
     *         alone exceeds the token limit
     */
    private String truncateIfNeeded(String text, String prefix) {
        int maxTokens = properties.getMaxTokens();

        // Character-type-aware token estimation (see estimateTokens for details)
        int prefixTokens = estimateTokens(prefix);
        int availableTokens = maxTokens - prefixTokens;

        if (availableTokens <= 0) {
            log.warn("Prefix alone exceeds token limit for model {}; returning empty text",
                    properties.getModelName());
            return "";
        }

        if (estimateTokens(text) <= availableTokens) {
            return text;
        }

        return truncateToTokenBudget(text, availableTokens);
    }

    /**
     * Estimates the number of tokens in the given text using character-type-aware weights:
     * <ul>
     *   <li>ASCII / Latin: 1 token per 4 characters (ceiling)</li>
     *   <li>CJK ideographs, Hiragana, Katakana, Hangul: 2 tokens per character</li>
     *   <li>Emoji / supplementary (code point > U+FFFF): 3 tokens per code point</li>
     * </ul>
     * Ceiling division for ASCII avoids underestimating and triggering over-limit submissions.
     */
    // Package-private for testability
    int estimateTokens(String text) {
        int tokens = 0;
        int asciiCount = 0;
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            if (cp > 0xFFFF) {
                tokens += (asciiCount + 3) / 4 + 3;
                asciiCount = 0;
            } else if (isCJKOrWideChar(cp)) {
                tokens += (asciiCount + 3) / 4 + 2;
                asciiCount = 0;
            } else {
                asciiCount++;
            }
            i += Character.charCount(cp);
        }
        tokens += (asciiCount + 3) / 4; // flush remaining ASCII with ceiling
        return tokens;
    }

    /**
     * Returns true for CJK ideographs and wide East-Asian script code points
     * that each tokenize as roughly 2 tokens.
     */
    private boolean isCJKOrWideChar(int cp) {
        Character.UnicodeBlock block = Character.UnicodeBlock.of(cp);
        return block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS
                || block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_A
                || block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_B
                || block == Character.UnicodeBlock.CJK_COMPATIBILITY_IDEOGRAPHS
                || block == Character.UnicodeBlock.HIRAGANA
                || block == Character.UnicodeBlock.KATAKANA
                || block == Character.UnicodeBlock.HANGUL_SYLLABLES
                || block == Character.UnicodeBlock.HANGUL_JAMO;
    }

    /**
     * Binary-searches for the longest code-point-aligned prefix of {@code text} whose
     * estimated token count is at most {@code maxTokens}. The binary search is O(n log n)
     * rather than the O(n²) of a naive scan.
     */
    private String truncateToTokenBudget(String text, int maxTokens) {
        int lo = 0, hi = text.codePointCount(0, text.length());
        while (lo < hi) {
            int mid = lo + (hi - lo + 1) / 2;
            int endIndex = text.offsetByCodePoints(0, mid);
            if (estimateTokens(text.substring(0, endIndex)) <= maxTokens) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        return text.substring(0, text.offsetByCodePoints(0, lo));
    }
}
