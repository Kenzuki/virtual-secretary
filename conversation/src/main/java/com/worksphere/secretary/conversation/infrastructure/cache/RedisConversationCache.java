package com.worksphere.secretary.conversation.infrastructure.cache;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.worksphere.secretary.conversation.domain.model.Conversation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

/**
 * Redis-based cache for active conversations.
 * Provides fast access with 1-hour TTL.
 * Cache failures are logged but don't break operations (best-effort caching).
 */
@Component
public class RedisConversationCache {

    private static final Logger logger = LoggerFactory.getLogger(RedisConversationCache.class);
    private static final Duration TTL = Duration.ofHours(1);

    private final RedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper;

    public RedisConversationCache(RedisTemplate<String, String> redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    /**
     * Stores a conversation in cache with 1-hour TTL.
     *
     * @param tenantId the tenant identifier
     * @param conversation the conversation to cache
     */
    public void put(UUID tenantId, Conversation conversation) {
        if (tenantId == null || conversation == null) {
            logger.warn("Cannot cache null conversation or tenant");
            return;
        }

        String key = ConversationCacheKey.generate(tenantId, conversation.getId());

        try {
            String json = objectMapper.writeValueAsString(conversation);
            redisTemplate.opsForValue().set(key, json, TTL);
            logger.debug("Cached conversation {} for tenant {}", conversation.getId(), tenantId);
        } catch (JsonProcessingException e) {
            logger.error("Failed to serialize conversation {} for caching", conversation.getId(), e);
        } catch (Exception e) {
            logger.error("Failed to cache conversation {} for tenant {}", conversation.getId(), tenantId, e);
        }
    }

    /**
     * Retrieves a conversation from cache.
     *
     * @param tenantId the tenant identifier
     * @param conversationId the conversation identifier
     * @return Optional containing the conversation if found in cache, empty otherwise
     */
    public Optional<Conversation> get(UUID tenantId, UUID conversationId) {
        if (tenantId == null || conversationId == null) {
            return Optional.empty();
        }

        String key = ConversationCacheKey.generate(tenantId, conversationId);

        try {
            String json = redisTemplate.opsForValue().get(key);
            if (json == null) {
                logger.debug("Cache miss for conversation {} of tenant {}", conversationId, tenantId);
                return Optional.empty();
            }

            Conversation conversation = objectMapper.readValue(json, Conversation.class);
            logger.debug("Cache hit for conversation {} of tenant {}", conversationId, tenantId);
            return Optional.of(conversation);
        } catch (JsonProcessingException e) {
            logger.error("Failed to deserialize conversation {} from cache", conversationId, e);
            return Optional.empty();
        } catch (Exception e) {
            logger.error("Failed to retrieve conversation {} for tenant {} from cache", conversationId, tenantId, e);
            return Optional.empty();
        }
    }

    /**
     * Removes a conversation from cache.
     *
     * @param tenantId the tenant identifier
     * @param conversationId the conversation identifier
     */
    public void evict(UUID tenantId, UUID conversationId) {
        if (tenantId == null || conversationId == null) {
            return;
        }

        String key = ConversationCacheKey.generate(tenantId, conversationId);

        try {
            redisTemplate.delete(key);
            logger.debug("Evicted conversation {} from cache for tenant {}", conversationId, tenantId);
        } catch (Exception e) {
            logger.error("Failed to evict conversation {} for tenant {} from cache", conversationId, tenantId, e);
        }
    }

    /**
     * Refreshes the TTL for a cached conversation.
     *
     * @param tenantId the tenant identifier
     * @param conversationId the conversation identifier
     */
    public void refresh(UUID tenantId, UUID conversationId) {
        if (tenantId == null || conversationId == null) {
            return;
        }

        String key = ConversationCacheKey.generate(tenantId, conversationId);

        try {
            redisTemplate.expire(key, TTL);
            logger.debug("Refreshed TTL for conversation {} of tenant {}", conversationId, tenantId);
        } catch (Exception e) {
            logger.error("Failed to refresh TTL for conversation {} of tenant {}", conversationId, tenantId, e);
        }
    }
}
