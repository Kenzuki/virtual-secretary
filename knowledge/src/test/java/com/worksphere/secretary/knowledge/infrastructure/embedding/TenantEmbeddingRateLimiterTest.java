package com.worksphere.secretary.knowledge.infrastructure.embedding;

import com.worksphere.secretary.knowledge.infrastructure.openai.OpenAIProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TenantEmbeddingRateLimiterTest {

    private TenantEmbeddingRateLimiter rateLimiter;
    private UUID tenantId;

    @BeforeEach
    void setUp() {
        OpenAIProperties properties = mock(OpenAIProperties.class);
        when(properties.getRateLimitRequestsPerMinute()).thenReturn(5);
        when(properties.getRateLimitBucketIdleExpiryMinutes()).thenReturn(10);
        rateLimiter = new TenantEmbeddingRateLimiter(properties);
        tenantId = UUID.randomUUID();
    }

    @Test
    void testWithinLimit_Succeeds() {
        // First 5 requests should succeed (limit is 5/min)
        for (int i = 0; i < 5; i++) {
            assertThat(rateLimiter.tryConsume(tenantId))
                    .as("Request %d should succeed", i + 1)
                    .isTrue();
        }
    }

    @Test
    void testExceedingLimit_ReturnsFalse() {
        // Exhaust the bucket
        for (int i = 0; i < 5; i++) {
            rateLimiter.tryConsume(tenantId);
        }

        // Next request should fail
        assertThat(rateLimiter.tryConsume(tenantId)).isFalse();
    }

    @Test
    void testDifferentTenants_HaveIsolatedBuckets() {
        UUID tenant1 = UUID.randomUUID();
        UUID tenant2 = UUID.randomUUID();

        // Exhaust tenant1's bucket
        for (int i = 0; i < 5; i++) {
            rateLimiter.tryConsume(tenant1);
        }
        assertThat(rateLimiter.tryConsume(tenant1)).isFalse();

        // tenant2's bucket is independent and still full
        assertThat(rateLimiter.tryConsume(tenant2)).isTrue();
    }

    @Test
    void testBulkTryConsume_ConsumesMultipleTokens() {
        // Consume 3 tokens atomically
        assertThat(rateLimiter.tryConsume(tenantId, 3)).isTrue();

        // Only 2 tokens remain; consuming 3 more should fail
        assertThat(rateLimiter.tryConsume(tenantId, 3)).isFalse();

        // But consuming 1 or 2 should still succeed
        assertThat(rateLimiter.tryConsume(tenantId, 2)).isTrue();
    }

    @Test
    void testEvictedTenantBucket_IsRecreatedFresh() {
        // Exhaust the bucket completely
        for (int i = 0; i < 5; i++) {
            assertThat(rateLimiter.tryConsume(tenantId)).isTrue();
        }
        assertThat(rateLimiter.tryConsume(tenantId)).isFalse();

        // Simulate TTL eviction by manual invalidation
        rateLimiter.getBuckets().invalidate(tenantId);

        // After eviction, tenant gets a fresh full bucket on next access
        assertThat(rateLimiter.tryConsume(tenantId))
                .as("Evicted tenant should get a fresh bucket")
                .isTrue();
    }
}
