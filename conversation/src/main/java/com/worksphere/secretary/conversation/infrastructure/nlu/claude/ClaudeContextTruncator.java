package com.worksphere.secretary.conversation.infrastructure.nlu.claude;

import com.worksphere.secretary.conversation.config.ContextManagementProperties;
import com.worksphere.secretary.conversation.domain.model.Turn;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Intelligently truncates conversation history when approaching token limits.
 * Uses a priority-based strategy to preserve important context while staying within budget.
 */
@Component
public class ClaudeContextTruncator {

    private static final Logger logger = LoggerFactory.getLogger(ClaudeContextTruncator.class);

    private final ContextManagementProperties properties;
    private final ClaudeTokenCounter tokenCounter;

    public ClaudeContextTruncator(
            ContextManagementProperties properties,
            ClaudeTokenCounter tokenCounter
    ) {
        this.properties = properties;
        this.tokenCounter = tokenCounter;
    }

    /**
     * Truncates conversation history to fit within token budget.
     * <p>
     * Truncation Strategy (Priority-based):
     * 1. Always keep: System prompt, current user message, accumulated slots
     * 2. Keep if possible: Turns with slot extractions (high value)
     * 3. Truncate first: Recent turns without slots
     * 4. Remove progressively: Older turns
     *
     * @param turns              Complete conversation history
     * @param systemPromptTokens Token count for system prompt
     * @param userMessageTokens  Token count for current user message
     * @param slotsTokens        Token count for accumulated slots
     * @return Truncated list of turns that fits within token budget
     */
    public List<Turn> truncate(
            List<Turn> turns,
            int systemPromptTokens,
            int userMessageTokens,
            int slotsTokens
    ) {
        if (turns.isEmpty()) {
            return turns;
        }

        // Calculate immutable token costs (always included)
        int immutableTokens = systemPromptTokens + userMessageTokens + slotsTokens;
        int targetTokens = properties.getTargetTokenCount();

        // Calculate available tokens for history
        int availableForHistory = targetTokens - immutableTokens;

        if (availableForHistory <= 0) {
            logger.warn("No tokens available for history. Immutable tokens: {}, Target: {}",
                    immutableTokens, targetTokens);
            return List.of();
        }

        // Calculate token cost for each turn
        List<TurnWithTokens> turnsWithTokens = turns.stream()
                .map(turn -> new TurnWithTokens(
                        turn,
                        tokenCounter.estimateTokens(formatTurn(turn)),
                        turn.hasExtractedSlots()
                ))
                .toList();

        // Separate important (has slots) vs normal turns
        List<TurnWithTokens> importantTurns = turnsWithTokens.stream()
                .filter(TurnWithTokens::isImportant)
                .sorted(Comparator.comparingInt(t -> -t.turn().getSequenceNumber())) // Newest first
                .toList();

        List<TurnWithTokens> normalTurns = turnsWithTokens.stream()
                .filter(t -> !t.isImportant())
                .sorted(Comparator.comparingInt(t -> -t.turn().getSequenceNumber())) // Newest first
                .toList();

        // Build result by adding turns within budget
        List<Turn> result = new ArrayList<>();
        int currentTokens = 0;

        // Add important turns first (high value)
        for (TurnWithTokens twt : importantTurns) {
            if (currentTokens + twt.tokenCount() <= availableForHistory) {
                result.add(twt.turn());
                currentTokens += twt.tokenCount();
            } else {
                logger.debug("Skipping important turn {} due to token budget", twt.turn().getSequenceNumber());
            }
        }

        // Fill remaining budget with normal turns
        for (TurnWithTokens twt : normalTurns) {
            if (currentTokens + twt.tokenCount() <= availableForHistory) {
                result.add(twt.turn());
                currentTokens += twt.tokenCount();
            } else {
                logger.debug("Skipping normal turn {} due to token budget", twt.turn().getSequenceNumber());
            }
        }

        // Restore chronological order
        result.sort(Comparator.comparingInt(Turn::getSequenceNumber));

        if (result.size() < turns.size()) {
            logger.info("Context truncated: {} turns -> {} turns, {} tokens used of {} available",
                    turns.size(),
                    result.size(),
                    currentTokens,
                    availableForHistory
            );
        }

        return result;
    }

    /**
     * Formats a turn for token counting (same format used in prompt).
     */
    private String formatTurn(Turn turn) {
        String role = turn.isUser() ? "User" : "Assistant";
        return role + ": " + turn.getContent();
    }

    /**
     * Helper record to track turn with its token cost and importance.
     */
    private record TurnWithTokens(
            Turn turn,
            int tokenCount,
            boolean isImportant
    ) {
    }
}
