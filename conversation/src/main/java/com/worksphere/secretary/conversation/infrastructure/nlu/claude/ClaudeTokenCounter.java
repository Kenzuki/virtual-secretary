package com.worksphere.secretary.conversation.infrastructure.nlu.claude;

import com.knuddels.jtokkit.Encodings;
import com.knuddels.jtokkit.api.Encoding;
import com.knuddels.jtokkit.api.EncodingRegistry;
import com.knuddels.jtokkit.api.EncodingType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.stereotype.Component;

/**
 * Handles token counting for Claude API interactions.
 * Uses jtokkit library with cl100k_base encoding as an approximation for Claude's tokenization.
 */
@Component
public class ClaudeTokenCounter {
    private static final Logger logger = LoggerFactory.getLogger(ClaudeTokenCounter.class);

    /**
     * Maximum tokens for Claude 3.5 Sonnet context window.
     */
    public static final int MAX_TOKENS = 200_000;

    /**
     * Reserved tokens for output/completion buffer.
     */
    public static final int OUTPUT_BUFFER = 8_192;

    /**
     * Maximum tokens available for input (context window - output buffer).
     */
    public static final int MAX_INPUT_TOKENS = MAX_TOKENS - OUTPUT_BUFFER;

    private final Encoding encoding;

    public ClaudeTokenCounter() {
        EncodingRegistry registry = Encodings.newDefaultEncodingRegistry();
        // Use cl100k_base as approximation for Claude (same as GPT-4)
        this.encoding = registry.getEncoding(EncodingType.CL100K_BASE);
        logger.info("ClaudeTokenCounter initialized with cl100k_base encoding");
    }

    /**
     * Estimates the number of tokens in the given text.
     * Note: This is an approximation using GPT-4's encoding as Claude doesn't expose its tokenizer.
     *
     * @param text Text to count tokens for
     * @return Estimated token count
     */
    public int estimateTokens(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        return encoding.countTokens(text);
    }

    /**
     * Estimates the total token count for a prompt.
     * Includes system message, user message, and conversation history.
     *
     * @param prompt Spring AI Prompt object
     * @return Estimated total token count
     */
    public int estimatePromptTokens(Prompt prompt) {
        if (prompt == null) {
            return 0;
        }

        int totalTokens = 0;
        for (var message : prompt.getInstructions()) {
            totalTokens += estimateTokens(message.getText());
        }

        logger.debug("Estimated prompt tokens: {}", totalTokens);
        return totalTokens;
    }

    /**
     * Extracts actual token usage from a ChatResponse metadata.
     * Falls back to empty usage if metadata is unavailable.
     *
     * @param response ChatResponse from Claude API
     * @return Actual token usage from response
     */
    public TokenUsage extractUsage(ChatResponse response) {
        if (response == null) {
            logger.warn("No metadata available in ChatResponse, returning empty usage");
            return TokenUsage.empty();
        }

        var metadata = response.getMetadata();
        var usage = metadata.getUsage();

        // Extract token counts from Spring AI Usage object
        // Note: Method names may vary by Spring AI version
        Integer promptTokensInt = usage.getPromptTokens();
        Integer outputTokensInt = null;
        Integer totalTokensInt = usage.getTotalTokens();

        // Try to get output/completion tokens (method name varies by version)
        try {
            // Try getGenerationTokens() first (newer versions)
            var method = usage.getClass().getMethod("getGenerationTokens");
            Object result = method.invoke(usage);
            if (result instanceof Integer) {
                outputTokensInt = (Integer) result;
            } else if (result instanceof Long) {
                outputTokensInt = ((Long) result).intValue();
            }
        } catch (Exception e) {
            // Fallback: calculate from total - prompt
            outputTokensInt = totalTokensInt - promptTokensInt;
        }

        long promptTokens = promptTokensInt;
        long completionTokens = outputTokensInt != null ? outputTokensInt : 0;
        long totalTokens = totalTokensInt;

        return new TokenUsage(
                (int) promptTokens,
                (int) completionTokens,
                (int) totalTokens
        );
    }

    /**
     * Checks if the given token count is within Claude's limits.
     *
     * @param tokenCount Number of tokens to check
     * @return true if within limits, false otherwise
     */
    public boolean isWithinLimit(int tokenCount) {
        return tokenCount <= MAX_INPUT_TOKENS;
    }

    /**
     * Checks if the given token count exceeds Claude's limits.
     *
     * @param tokenCount Number of tokens to check
     * @return true if exceeds limits, false otherwise
     */
    public boolean exceedsLimit(int tokenCount) {
        return tokenCount > MAX_INPUT_TOKENS;
    }

    /**
     * Calculates tokens remaining in the budget after accounting for the given count.
     *
     * @param usedTokens Number of tokens already used
     * @return Remaining tokens available
     */
    public int tokensRemaining(int usedTokens) {
        return Math.max(0, MAX_INPUT_TOKENS - usedTokens);
    }
}
