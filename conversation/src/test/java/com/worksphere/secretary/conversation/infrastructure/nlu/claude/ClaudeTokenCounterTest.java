package com.worksphere.secretary.conversation.infrastructure.nlu.claude;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.messages.UserMessage;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit tests for ClaudeTokenCounter.
 */
class ClaudeTokenCounterTest {

    private ClaudeTokenCounter tokenCounter;

    @BeforeEach
    void setUp() {
        tokenCounter = new ClaudeTokenCounter();
    }

    @Test
    void shouldEstimateTokensForSimpleText() {
        String text = "Hello, how are you?";
        int tokens = tokenCounter.estimateTokens(text);

        // Simple text should have a reasonable token count
        assertThat(tokens).isGreaterThan(0).isLessThan(20);
    }

    @Test
    void shouldReturnZeroForNullText() {
        assertThat(tokenCounter.estimateTokens(null)).isEqualTo(0);
    }

    @Test
    void shouldReturnZeroForEmptyText() {
        assertThat(tokenCounter.estimateTokens("")).isEqualTo(0);
    }

    @Test
    void shouldEstimatePromptTokens() {
        UserMessage message = new UserMessage("Test message");
        Prompt prompt = new Prompt(List.of(message));

        int tokens = tokenCounter.estimatePromptTokens(prompt);

        assertThat(tokens).isGreaterThan(0);
    }

    @Test
    void shouldReturnZeroForNullPrompt() {
        assertThat(tokenCounter.estimatePromptTokens(null)).isEqualTo(0);
    }

    @Test
    void shouldExtractUsageFromResponse() {
        // Mock ChatResponse with usage data
        ChatResponse response = mock(ChatResponse.class);
        ChatResponseMetadata metadata = mock(ChatResponseMetadata.class);
        Usage usage = mock(Usage.class);

        when(response.getMetadata()).thenReturn(metadata);
        when(metadata.getUsage()).thenReturn(usage);
        when(usage.getPromptTokens()).thenReturn(100);
        when(usage.getCompletionTokens()).thenReturn(50);
        when(usage.getTotalTokens()).thenReturn(150);

        TokenUsage result = tokenCounter.extractUsage(response);

        assertThat(result.promptTokens()).isEqualTo(100);
        assertThat(result.completionTokens()).isEqualTo(50);
        assertThat(result.totalTokens()).isEqualTo(150);
    }

    @Test
    void shouldReturnEmptyUsageForNullResponse() {
        TokenUsage result = tokenCounter.extractUsage(null);

        assertThat(result).isEqualTo(TokenUsage.empty());
    }

    @Test
    void shouldCheckIfWithinLimit() {
        assertThat(tokenCounter.isWithinLimit(100_000)).isTrue();
        assertThat(tokenCounter.isWithinLimit(ClaudeTokenCounter.MAX_INPUT_TOKENS)).isTrue();
        assertThat(tokenCounter.isWithinLimit(ClaudeTokenCounter.MAX_INPUT_TOKENS + 1)).isFalse();
    }

    @Test
    void shouldCheckIfExceedsLimit() {
        assertThat(tokenCounter.exceedsLimit(100_000)).isFalse();
        assertThat(tokenCounter.exceedsLimit(ClaudeTokenCounter.MAX_INPUT_TOKENS)).isFalse();
        assertThat(tokenCounter.exceedsLimit(ClaudeTokenCounter.MAX_INPUT_TOKENS + 1)).isTrue();
    }

    @Test
    void shouldCalculateTokensRemaining() {
        int used = 50_000;
        int remaining = tokenCounter.tokensRemaining(used);

        assertThat(remaining).isEqualTo(ClaudeTokenCounter.MAX_INPUT_TOKENS - used);
    }

    @Test
    void shouldReturnZeroForNegativeRemaining() {
        int used = ClaudeTokenCounter.MAX_INPUT_TOKENS + 1000;
        int remaining = tokenCounter.tokensRemaining(used);

        assertThat(remaining).isEqualTo(0);
    }

    @Test
    void shouldExtractUsageUsingCompletionTokensDirectly() {
        ChatResponse response = mock(ChatResponse.class);
        ChatResponseMetadata metadata = mock(ChatResponseMetadata.class);
        Usage usage = mock(Usage.class);

        when(response.getMetadata()).thenReturn(metadata);
        when(metadata.getUsage()).thenReturn(usage);
        when(usage.getPromptTokens()).thenReturn(100);
        when(usage.getCompletionTokens()).thenReturn(75);
        when(usage.getTotalTokens()).thenReturn(175);

        TokenUsage result = tokenCounter.extractUsage(response);

        assertThat(result.promptTokens()).isEqualTo(100);
        assertThat(result.completionTokens()).isEqualTo(75);
        assertThat(result.totalTokens()).isEqualTo(175);
    }

    @Test
    void shouldHandleNullTokenCountsGracefully() {
        ChatResponse response = mock(ChatResponse.class);
        ChatResponseMetadata metadata = mock(ChatResponseMetadata.class);
        Usage usage = mock(Usage.class);

        when(response.getMetadata()).thenReturn(metadata);
        when(metadata.getUsage()).thenReturn(usage);
        when(usage.getPromptTokens()).thenReturn(0);
        when(usage.getCompletionTokens()).thenReturn(0);
        when(usage.getTotalTokens()).thenReturn(0);

        TokenUsage result = tokenCounter.extractUsage(response);

        assertThat(result.promptTokens()).isEqualTo(0);
        assertThat(result.completionTokens()).isEqualTo(0);
        assertThat(result.totalTokens()).isEqualTo(0);
    }

    @Test
    void shouldEstimateConsistentlyForSameText() {
        String text = "This is a test message for consistency.";

        int tokens1 = tokenCounter.estimateTokens(text);
        int tokens2 = tokenCounter.estimateTokens(text);

        assertThat(tokens1).isEqualTo(tokens2);
    }

    @Test
    void shouldEstimateMoreTokensForLongerText() {
        String shortText = "Hello";
        String longText = "This is a much longer text that should have significantly more tokens than the short one.";

        int shortTokens = tokenCounter.estimateTokens(shortText);
        int longTokens = tokenCounter.estimateTokens(longText);

        assertThat(longTokens).isGreaterThan(shortTokens);
    }
}
