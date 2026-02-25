package com.worksphere.secretary.telephony.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * Configuration for Redis-backed caching (Etap 10.3 - Performance Tuning).
 * <p>
 * Caches:
 * - calls: 10-minute TTL for active call lookups
 * - sessions: 1-minute TTL for media stream session lookups
 * - statistics: 1-hour TTL for call statistics queries
 * - phoneNumbers: 30-minute TTL for phone-number → tenant routing (hot path, rarely changes)
 * <p>
 * Only active when cache type is set to redis (disabled for tests with cache type none).
 */
@Configuration
@EnableCaching
@ConditionalOnProperty(name = "spring.cache.type", havingValue = "redis")
public class CacheConfiguration {

    @Bean
    public CacheManager cacheManager(RedisConnectionFactory connectionFactory) {
        // Use builder with enableDefaultTyping to embed @class metadata in cached JSON,
        // ensuring proper deserialization of domain objects (e.g. Call) instead of LinkedHashMap
        GenericJacksonJsonRedisSerializer serializer = GenericJacksonJsonRedisSerializer.builder()
                .enableDefaultTyping(BasicPolymorphicTypeValidator.builder()
                        .allowIfSubType("com.worksphere.secretary.")
                        .build())
                .build();

        // Default cache configuration with 5-minute TTL
        // NOTE: Removed disableCachingNullValues() to allow caching empty Optionals
        // This is a temporary workaround for Jackson/SpEL incompatibility with Optional.isPresent()
        RedisCacheConfiguration defaultConfig = RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(Duration.ofMinutes(5))
                .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(serializer));

        // Specific cache configurations with optimized TTLs
        Map<String, RedisCacheConfiguration> cacheConfigurations = new HashMap<>();

        // Call cache - longer TTL as calls don't change frequently during conversation
        cacheConfigurations.put("calls", defaultConfig.entryTtl(Duration.ofMinutes(10)));

        // Session cache - shorter TTL as sessions are more dynamic
        cacheConfigurations.put("sessions", defaultConfig.entryTtl(Duration.ofMinutes(1)));

        // Statistics cache - longer TTL as stats are expensive to compute
        cacheConfigurations.put("statistics", defaultConfig.entryTtl(Duration.ofHours(1)));

        // Phone number → tenant routing - long TTL (rarely changes, hot path)
        cacheConfigurations.put("phoneNumbers", defaultConfig.entryTtl(Duration.ofMinutes(30)));

        return RedisCacheManager.builder(connectionFactory)
                .cacheDefaults(defaultConfig)
                .withInitialCacheConfigurations(cacheConfigurations)
                .build();
    }
}
