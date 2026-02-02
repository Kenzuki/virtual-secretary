package com.worksphere.secretary.conversation.domain.model;

import com.worksphere.secretary.domain.core.ValueObject;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Value object encapsulating conversation context for LLM.
 * Contains recent turn history and accumulated slots.
 */
public final class ConversationContext implements ValueObject {

    private final List<Turn> recentTurns;
    private final ConversationSlot accumulatedSlots;
    private final Intent currentIntent;

    private ConversationContext(
            List<Turn> recentTurns,
            ConversationSlot accumulatedSlots,
            Intent currentIntent
    ) {
        this.recentTurns = Collections.unmodifiableList(recentTurns);
        this.accumulatedSlots = accumulatedSlots;
        this.currentIntent = currentIntent;
    }

    /**
     * Creates a conversation context.
     *
     * @param recentTurns the recent turns (last N turns)
     * @param accumulatedSlots the accumulated slots across the conversation
     * @param currentIntent the current conversation intent
     * @return a new ConversationContext instance
     */
    public static ConversationContext of(
            List<Turn> recentTurns,
            ConversationSlot accumulatedSlots,
            Intent currentIntent
    ) {
        return new ConversationContext(
                recentTurns != null ? recentTurns : Collections.emptyList(),
                accumulatedSlots != null ? accumulatedSlots : ConversationSlot.empty(),
                currentIntent
        );
    }

    /**
     * @return immutable list of recent turns
     */
    public List<Turn> getRecentTurns() {
        return recentTurns;
    }

    /**
     * @return the accumulated slots
     */
    public ConversationSlot getAccumulatedSlots() {
        return accumulatedSlots;
    }

    /**
     * @return the current intent (may be null)
     */
    public Intent getCurrentIntent() {
        return currentIntent;
    }

    /**
     * @return the number of recent turns
     */
    public int getTurnCount() {
        return recentTurns.size();
    }

    /**
     * @return true if there are no turns
     */
    public boolean isEmpty() {
        return recentTurns.isEmpty();
    }

    /**
     * @return true if there are accumulated slots
     */
    public boolean hasSlots() {
        return !accumulatedSlots.isEmpty();
    }

    /**
     * Gets the last user turn if present.
     *
     * @return the last user turn or null
     */
    public Turn getLastUserTurn() {
        for (int i = recentTurns.size() - 1; i >= 0; i--) {
            Turn turn = recentTurns.get(i);
            if (turn.isUser()) {
                return turn;
            }
        }
        return null;
    }

    /**
     * Gets the last assistant turn if present.
     *
     * @return the last assistant turn or null
     */
    public Turn getLastAssistantTurn() {
        for (int i = recentTurns.size() - 1; i >= 0; i--) {
            Turn turn = recentTurns.get(i);
            if (turn.isAssistant()) {
                return turn;
            }
        }
        return null;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ConversationContext that = (ConversationContext) o;
        return Objects.equals(recentTurns, that.recentTurns)
                && Objects.equals(accumulatedSlots, that.accumulatedSlots)
                && Objects.equals(currentIntent, that.currentIntent);
    }

    @Override
    public int hashCode() {
        return Objects.hash(recentTurns, accumulatedSlots, currentIntent);
    }

    @Override
    public String toString() {
        return String.format("ConversationContext{turns=%d, slots=%s, intent=%s}",
                recentTurns.size(), accumulatedSlots, currentIntent);
    }
}
