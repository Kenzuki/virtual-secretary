package com.worksphere.secretary.conversation.infrastructure.nlu.claude;

import com.worksphere.secretary.conversation.config.ContextManagementProperties;
import com.worksphere.secretary.conversation.domain.model.Confidence;
import com.worksphere.secretary.conversation.domain.model.Intent;
import com.worksphere.secretary.conversation.domain.model.IntentType;
import com.worksphere.secretary.conversation.domain.model.Turn;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit tests for ClaudeContextTruncator.
 */
class ClaudeContextTruncatorTest {

    private ClaudeContextTruncator truncator;
    private ContextManagementProperties properties;

    private static final UUID TENANT_ID = UUID.randomUUID();
    private static final UUID CONVERSATION_ID = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        ClaudeTokenCounter tokenCounter = mock(ClaudeTokenCounter.class);
        properties = new ContextManagementProperties();
        properties.setMaxInputTokens(1000);
        properties.setSafetyMargin(0.8); // 800 token target

        truncator = new ClaudeContextTruncator(properties, tokenCounter);

        // Default token estimation (simplified for testing)
        when(tokenCounter.estimateTokens(anyString())).thenReturn(50);
    }

    @Test
    void shouldReturnEmptyListForEmptyTurns() {
        List<Turn> result = truncator.truncate(
                Collections.emptyList(),
                100, 50, 20
        );

        assertThat(result).isEmpty();
    }

    @Test
    void shouldReturnOriginalTurnsWhenWithinBudget() {
        List<Turn> turns = createTurns(3);

        // System: 100, User: 50, Slots: 20 = 170 immutable
        // Available for history: 800 - 170 = 630
        // 3 turns * 50 tokens = 150 tokens (well within budget)
        List<Turn> result = truncator.truncate(turns, 100, 50, 20);

        assertThat(result).hasSize(3);
        assertThat(result).containsExactlyElementsOf(turns);
    }

    @Test
    void shouldTruncateWhenExceedingBudget() {
        // Create many turns that will exceed budget
        List<Turn> turns = createTurns(20);

        // System: 100, User: 50, Slots: 20 = 170 immutable
        // Available for history: 800 - 170 = 630
        // 20 turns * 50 tokens = 1000 tokens (exceeds 630)
        List<Turn> result = truncator.truncate(turns, 100, 50, 20);

        // Should truncate to fit within budget
        assertThat(result.size()).isLessThan(20);
        assertThat(result.size()).isGreaterThan(0);
    }

    @Test
    void shouldPreserveTurnsWithSlots() {
        // Create turns: some with slots (important), some without
        List<Turn> turns = new ArrayList<>();

        // Turn 0: Normal turn (no slots)
        turns.add(Turn.user(CONVERSATION_ID, TENANT_ID, 0, "Hello", null, null, null, Clock.systemDefaultZone()));

        // Turn 1: Important turn (has slots)
        Map<String, String> slots = Map.of("service", "haircut");
        turns.add(Turn.user(CONVERSATION_ID, TENANT_ID, 1, "I want a haircut",
                Intent.of(IntentType.BOOK_APPOINTMENT), slots, Confidence.of(0.9), Clock.systemDefaultZone()));

        // Turn 2: Normal turn (no slots)
        turns.add(Turn.user(CONVERSATION_ID, TENANT_ID, 2, "What time?", null, null, null, Clock.systemDefaultZone()));

        // Turn 3: Important turn (has slots)
        Map<String, String> slots2 = Map.of("date", "tomorrow");
        turns.add(Turn.user(CONVERSATION_ID, TENANT_ID, 3, "Tomorrow please",
                Intent.of(IntentType.BOOK_APPOINTMENT), slots2, Confidence.of(0.9), Clock.systemDefaultZone()));

        // Set very tight budget to force truncation
        properties.setMaxInputTokens(300);

        List<Turn> result = truncator.truncate(turns, 100, 50, 20);

        // Important turns (with slots) should be prioritized
        assertThat(result).isNotEmpty();

        // Check if important turns are more likely to be preserved
        long importantTurnsInResult = result.stream()
                .filter(Turn::hasExtractedSlots)
                .count();

        // At least some important turns should be preserved
        assertThat(importantTurnsInResult).isGreaterThan(0);
    }

    @Test
    void shouldReturnEmptyWhenNoSpaceForHistory() {
        List<Turn> turns = createTurns(5);

        // Set immutable tokens to exceed target
        int systemTokens = 500;
        int userTokens = 300;
        int slotsTokens = 100;
        // Total immutable: 900, target: 800 → no space for history

        List<Turn> result = truncator.truncate(turns, systemTokens, userTokens, slotsTokens);

        assertThat(result).isEmpty();
    }

    @Test
    void shouldMaintainChronologicalOrder() {
        List<Turn> turns = createTurns(10);

        List<Turn> result = truncator.truncate(turns, 100, 50, 20);

        // Check that remaining turns are in chronological order
        for (int i = 0; i < result.size() - 1; i++) {
            assertThat(result.get(i).getSequenceNumber())
                    .isLessThan(result.get(i + 1).getSequenceNumber());
        }
    }

    @Test
    void shouldPreferNewerTurnsWhenAllEqual() {
        List<Turn> turns = createTurns(20);

        // Set tight budget
        properties.setMaxInputTokens(400);

        List<Turn> result = truncator.truncate(turns, 100, 50, 20);

        // Newer turns (higher sequence numbers) should be preferred
        if (!result.isEmpty()) {
            // At least some of the newest turns should be present
            Turn newestTurn = turns.getLast();
            boolean containsNewestTurn = result.stream()
                    .anyMatch(t -> t.getSequenceNumber() == newestTurn.getSequenceNumber());
            assertThat(containsNewestTurn).isTrue();

            // It's more likely newer turns are preserved
            // (This is probabilistic but should hold in most cases)
        }
    }

    @Test
    void shouldHandleSingleTurn() {
        List<Turn> turns = createTurns(1);

        List<Turn> result = truncator.truncate(turns, 100, 50, 20);

        assertThat(result).hasSize(1);
        assertThat(result.getFirst()).isEqualTo(turns.getFirst());
    }

    @Test
    void shouldHandleAllTurnsHavingSlots() {
        List<Turn> turns = new ArrayList<>();

        for (int i = 0; i < 5; i++) {
            Map<String, String> slots = Map.of("slot" + i, "value" + i);
            turns.add(Turn.user(CONVERSATION_ID, TENANT_ID, i, "Message " + i,
                    Intent.of(IntentType.BOOK_APPOINTMENT), slots, Confidence.of(0.9), Clock.systemDefaultZone()));
        }

        List<Turn> result = truncator.truncate(turns, 100, 50, 20);

        // All turns are important, should truncate based on token budget
        assertThat(result).isNotEmpty();
        assertThat(result.size()).isLessThanOrEqualTo(5);
    }

    /**
     * Helper method to create test turns.
     */
    private List<Turn> createTurns(int count) {
        List<Turn> turns = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            turns.add(Turn.user(
                    CONVERSATION_ID,
                    TENANT_ID,
                    i,
                    "User message " + i,
                    null,
                    null,
                    null,
                    Clock.systemDefaultZone()
            ));
        }
        return turns;
    }
}
