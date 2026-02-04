package com.worksphere.secretary.telephony.infrastructure.elevenlabs;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.worksphere.secretary.telephony.config.ElevenLabsProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

/**
 * Redis-based cache for ElevenLabs TTS audio chunks.
 * Uses SHA-256 hashing for cache keys based on text, voice ID, and voice settings.
 */
@Component
public class ElevenLabsCache {

    private static final Logger logger = LoggerFactory.getLogger(ElevenLabsCache.class);
    private static final TypeReference<List<byte[]>> AUDIO_CHUNKS_TYPE = new TypeReference<>() {};

    private final RedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper;
    private final ElevenLabsProperties properties;

    // Cache statistics
    private long cacheHits = 0;
    private long cacheMisses = 0;

    public ElevenLabsCache(
            RedisTemplate<String, String> redisTemplate,
            ObjectMapper objectMapper,
            ElevenLabsProperties properties
    ) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    /**
     * Retrieves cached audio chunks for the given text and voice configuration.
     *
     * @param text          Text that was synthesized
     * @param voiceId       Voice ID used
     * @param voiceSettings Voice settings used
     * @return Optional containing cached audio chunks, or empty if not found
     */
    public Optional<List<byte[]>> get(
            String text,
            String voiceId,
            ElevenLabsProperties.VoiceSettings voiceSettings
    ) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }

        String key = generateCacheKey(text, voiceId, voiceSettings);

        try {
            String json = redisTemplate.opsForValue().get(key);
            if (json == null) {
                cacheMisses++;
                logger.debug("Cache miss for TTS: key={}", key);
                return Optional.empty();
            }

            List<byte[]> chunks = objectMapper.readValue(json, AUDIO_CHUNKS_TYPE);
            cacheHits++;
            logger.debug("Cache hit for TTS: key={}, chunks={}", key, chunks.size());
            return Optional.of(chunks);

        } catch (JsonProcessingException e) {
            logger.error("Failed to deserialize cached audio for key={}", key, e);
            return Optional.empty();
        } catch (Exception e) {
            logger.error("Failed to retrieve cached audio for key={}", key, e);
            return Optional.empty();
        }
    }

    /**
     * Stores audio chunks in cache asynchronously.
     *
     * @param text          Text that was synthesized
     * @param voiceId       Voice ID used
     * @param voiceSettings Voice settings used
     * @param chunks        Audio chunks to cache
     */
    @Async
    public void put(
            String text,
            String voiceId,
            ElevenLabsProperties.VoiceSettings voiceSettings,
            List<byte[]> chunks
    ) {
        if (text == null || text.isBlank() || chunks == null || chunks.isEmpty()) {
            logger.warn("Cannot cache null or empty TTS audio");
            return;
        }

        String key = generateCacheKey(text, voiceId, voiceSettings);

        try {
            String json = objectMapper.writeValueAsString(chunks);
            redisTemplate.opsForValue().set(key, json, properties.cache().ttl());
            logger.debug("Cached TTS audio: key={}, chunks={}, ttl={}", key, chunks.size(), properties.cache().ttl());
        } catch (JsonProcessingException e) {
            logger.error("Failed to serialize audio chunks for caching: key={}", key, e);
        } catch (Exception e) {
            logger.error("Failed to cache audio chunks: key={}", key, e);
        }
    }

    /**
     * Generates a cache key using SHA-256 hash of text, voice ID, and settings.
     *
     * @param text          Text to synthesize
     * @param voiceId       Voice ID
     * @param voiceSettings Voice settings
     * @return Cache key with configured prefix
     */
    private String generateCacheKey(
            String text,
            String voiceId,
            ElevenLabsProperties.VoiceSettings voiceSettings
    ) {
        try {
            String input = String.format("%s:%s:%.2f:%.2f",
                    text,
                    voiceId,
                    voiceSettings.stability(),
                    voiceSettings.similarityBoost()
            );

            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            String base64Hash = Base64.getEncoder().encodeToString(hash);

            return properties.cache().keyPrefix() + base64Hash;

        } catch (NoSuchAlgorithmException e) {
            // This should never happen as SHA-256 is always available
            throw new RuntimeException("SHA-256 algorithm not available", e);
        }
    }

    /**
     * Gets cache statistics.
     *
     * @return Cache statistics object
     */
    public CacheStats getStats() {
        try {
            var keys = redisTemplate.keys(properties.cache().keyPrefix() + "*");
            long totalKeys = keys != null ? keys.size() : 0;
            double hitRate = (cacheHits + cacheMisses) == 0 ? 0.0 :
                    (double) cacheHits / (cacheHits + cacheMisses);

            return new CacheStats(cacheHits, cacheMisses, hitRate, totalKeys);

        } catch (Exception e) {
            logger.error("Failed to retrieve cache stats", e);
            double hitRate = (cacheHits + cacheMisses) == 0 ? 0.0 :
                    (double) cacheHits / (cacheHits + cacheMisses);
            return new CacheStats(cacheHits, cacheMisses, hitRate, 0);
        }
    }

    /**
     * Cache statistics record.
     */
    public record CacheStats(
            long hits,
            long misses,
            double hitRate,
            long totalEntries
    ) {}
}
