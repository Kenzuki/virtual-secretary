package com.worksphere.secretary.conversation.domain.model;

import org.jspecify.annotations.NonNull;

import java.util.UUID;

/**
 * Value object representing a conversation identifier.
 */
public record ConversationId(UUID value) {

    /**
     * Compact constructor with validation.
     */
    public ConversationId {
        if (value == null) {
            throw new IllegalArgumentException("Conversation ID cannot be null");
        }
    }

    /**
     * Creates a ConversationId from a UUID.
     *
     * @param uuid the UUID value
     * @return a new ConversationId instance
     */
    public static ConversationId of(UUID uuid) {
        return new ConversationId(uuid);
    }

    /**
     * Creates a ConversationId from a string representation of a UUID.
     *
     * @param value the string representation of the UUID
     * @return a new ConversationId instance
     * @throws IllegalArgumentException if the string is not a valid UUID
     */
    public static ConversationId of(String value) {
        try {
            return new ConversationId(UUID.fromString(value));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid conversation ID format: " + value, e);
        }
    }

    /**
     * Generates a new random ConversationId.
     *
     * @return a new ConversationId with a random UUID
     */
    public static ConversationId generate() {
        return new ConversationId(UUID.randomUUID());
    }

    @Override
    public @NonNull String toString() {
        return value.toString();
    }
}
