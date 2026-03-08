package com.worksphere.secretary.knowledge.infrastructure.embedding;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.worksphere.secretary.knowledge.infrastructure.openai.OpenAIProperties;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Per-tenant rate limiter for embedding requests.
 * Protects against cost abuse and ensures fairness between tenants.
 * Only active when the OpenAI embedding provider is configured.
 *
 * <p>Tenant buckets are stored in a Caffeine cache with {@code expireAfterAccess} TTL so
 * that buckets for idle tenants are automatically evicted rather than accumulating forever.
 * An evicted bucket is recreated fresh on next access; any remaining token capacity is
 * silently discarded — this is acceptable because a tenant idle long enough for eviction
 * has effectively cooled down.
 */
@Component
@ConditionalOnProperty(name = "embedding.provider", havingValue = "OPENAI", matchIfMissing = true)
public class TenantEmbeddingRateLimiter {

    private static final Logger logger = LoggerFactory.getLogger(TenantEmbeddingRateLimiter.class);

    private final Cache<UUID, Bucket> buckets;
    private final int requestsPerMinute;

    public TenantEmbeddingRateLimiter(OpenAIProperties properties) {
        this.requestsPerMinute = properties.getRateLimitRequestsPerMinute();
        this.buckets = Caffeine.newBuilder()
                .expireAfterAccess(properties.getRateLimitBucketIdleExpiryMinutes(), TimeUnit.MINUTES)
                .build();
    }

    /**
     * Attempts to consume one token from the tenant's bucket.
     */
    public boolean tryConsume(UUID tenantId) {
        return tryConsume(tenantId, 1);
    }

    /**
     * Attempts to consume the given number of tokens from the tenant's bucket.
     * Used for bulk operations to atomically check capacity for the entire batch.
     */
    public boolean tryConsume(UUID tenantId, long tokens) {
        Bucket bucket = buckets.get(tenantId, this::createBucket);
        boolean allowed = bucket.tryConsume(tokens);
        if (!allowed) {
            logger.warn("Rate limit exceeded for tenant {} (requested {} tokens, limit: {}/min)",
                    tenantId, tokens, requestsPerMinute);
        }
        return allowed;
    }

    private Bucket createBucket(UUID tenantId) {
        Bandwidth limit = Bandwidth.builder()
                .capacity(requestsPerMinute)
                .refillGreedy(requestsPerMinute, Duration.ofMinutes(1))
                .build();
        return Bucket.builder()
                .addLimit(limit)
                .build();
    }

    // Package-private for testing only
    Cache<UUID, Bucket> getBuckets() {
        return buckets;
    }
}
