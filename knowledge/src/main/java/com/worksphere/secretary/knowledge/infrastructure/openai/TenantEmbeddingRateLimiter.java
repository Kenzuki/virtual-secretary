package com.worksphere.secretary.knowledge.infrastructure.openai;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-tenant rate limiter for OpenAI embedding requests.
 * Protects against cost abuse and ensures fairness between tenants.
 * Only active when the OpenAI embedding provider is configured.
 */
@Component
@ConditionalOnProperty(name = "embedding.provider", havingValue = "OPENAI", matchIfMissing = true)
public class TenantEmbeddingRateLimiter {

    private static final Logger logger = LoggerFactory.getLogger(TenantEmbeddingRateLimiter.class);

    private final ConcurrentHashMap<UUID, Bucket> buckets = new ConcurrentHashMap<>();
    private final int requestsPerMinute;

    public TenantEmbeddingRateLimiter(OpenAIProperties properties) {
        this.requestsPerMinute = properties.getRateLimitRequestsPerMinute();
    }

    /**
     * Attempts to consume one token from the tenant's bucket.
     *
     * @param tenantId tenant identifier
     * @return true if the request is allowed, false if rate limited
     */
    public boolean tryConsume(UUID tenantId) {
        return tryConsume(tenantId, 1);
    }

    /**
     * Attempts to consume the given number of tokens from the tenant's bucket.
     * Used for bulk operations to atomically check capacity for the entire batch.
     *
     * @param tenantId tenant identifier
     * @param tokens   number of tokens to consume
     * @return true if the request is allowed, false if rate limited
     */
    public boolean tryConsume(UUID tenantId, long tokens) {
        Bucket bucket = buckets.computeIfAbsent(tenantId, this::createBucket);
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
}
