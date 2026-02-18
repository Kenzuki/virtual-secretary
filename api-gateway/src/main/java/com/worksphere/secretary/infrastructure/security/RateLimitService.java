package com.worksphere.secretary.infrastructure.security;

import com.worksphere.secretary.infrastructure.config.ApiProperties;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Service for enforcing per-identifier rate limits using Bucket4j token buckets.
 * Buckets are stored in-memory and created lazily on first access.
 */
@Service
public class RateLimitService {

    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();
    private final ApiProperties apiProperties;

    public RateLimitService(ApiProperties apiProperties) {
        this.apiProperties = apiProperties;
    }

    /**
     * Attempts to consume one token from the bucket for the given key.
     *
     * @param key rate limit identifier (e.g. "tenant:abc" or "ip:1.2.3.4")
     * @return probe with remaining tokens and wait time if rejected
     */
    public ConsumptionProbe tryConsume(String key) {
        Bucket bucket = buckets.computeIfAbsent(key, this::createBucket);
        return bucket.tryConsumeAndReturnRemaining(1);
    }

    private Bucket createBucket(String key) {
        ApiProperties.RateLimiting limits = apiProperties.rateLimiting();

        Bandwidth perMinute = Bandwidth.builder()
                .capacity(limits.requestsPerMinute())
                .refillGreedy(limits.requestsPerMinute(), Duration.ofMinutes(1))
                .build();

        Bandwidth perDay = Bandwidth.builder()
                .capacity(limits.requestsPerDay())
                .refillGreedy(limits.requestsPerDay(), Duration.ofDays(1))
                .build();

        return Bucket.builder()
                .addLimit(perMinute)
                .addLimit(perDay)
                .build();
    }
}
