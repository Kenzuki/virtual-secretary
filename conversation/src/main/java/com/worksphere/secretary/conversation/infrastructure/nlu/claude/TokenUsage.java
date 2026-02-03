package com.worksphere.secretary.conversation.infrastructure.nlu.claude;

/**
 * Value object representing token usage for a Claude API call.
 *
 * @param promptTokens     Number of tokens in the prompt (input)
 * @param completionTokens Number of tokens in the completion (output)
 * @param totalTokens      Total tokens used (prompt + completion)
 */
public record TokenUsage(
        int promptTokens,
        int completionTokens,
        int totalTokens
) {
    /**
     * Creates an empty token usage with all counts at zero.
     */
    public static TokenUsage empty() {
        return new TokenUsage(0, 0, 0);
    }

    /**
     * Creates a TokenUsage instance from individual counts.
     */
    public static TokenUsage of(int promptTokens, int completionTokens) {
        return new TokenUsage(promptTokens, completionTokens, promptTokens + completionTokens);
    }
}
