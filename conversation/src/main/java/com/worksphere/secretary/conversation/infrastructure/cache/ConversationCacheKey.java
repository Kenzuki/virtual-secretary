package com.worksphere.secretary.conversation.infrastructure.cache;

import java.util.UUID;

/**
 * Utility class for generating Redis cache keys for conversations.
 */
public class ConversationCacheKey {

    private static final String PREFIX = "conversation";

    private ConversationCacheKey() {
        // Utility class
    }

    /**
     * Generates a cache key for a specific conversation.
     * Format: "conversation:{tenantId}:{conversationId}"
     *
     * @param tenantId the tenant identifier
     * @param conversationId the conversation identifier
     * @return the cache key
     */
    public static String generate(UUID tenantId, UUID conversationId) {
        return String.format("%s:%s:%s", PREFIX, tenantId, conversationId);
    }

    /**
     * Generates a pattern for all conversations of a tenant.
     * Format: "conversation:{tenantId}:*"
     *
     * @param tenantId the tenant identifier
     * @return the cache key pattern
     */
    public static String tenantPattern(UUID tenantId) {
        return String.format("%s:%s:*", PREFIX, tenantId);
    }
}
