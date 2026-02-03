package com.worksphere.secretary.conversation.application;

import com.worksphere.secretary.conversation.domain.model.ConversationId;
import com.worksphere.secretary.conversation.domain.model.ConversationTokenUsage;
import com.worksphere.secretary.conversation.infrastructure.nlu.claude.TokenUsage;
import com.worksphere.secretary.conversation.repository.TokenUsageRepository;
import com.worksphere.secretary.domain.common.TenantId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * Application service for managing and tracking token usage.
 * Provides methods for recording usage and querying statistics for billing/analytics.
 */
@Service
public class TokenUsageService {

    private static final Logger logger = LoggerFactory.getLogger(TokenUsageService.class);

    private final TokenUsageRepository repository;

    public TokenUsageService(TokenUsageRepository repository) {
        this.repository = repository;
    }

    /**
     * Records token usage for a Claude API call.
     * This method is transactional and will persist the usage to the database.
     *
     * @param tenantId       The tenant ID
     * @param conversationId The conversation ID (may be null for non-conversational calls)
     * @param usage          The token usage information
     * @param modelName      The Claude model name (e.g., "claude-3-5-sonnet-20241022")
     */
    @Transactional
    public void recordUsage(
            TenantId tenantId,
            ConversationId conversationId,
            TokenUsage usage,
            String modelName
    ) {
        if (usage == null || usage.totalTokens() == 0) {
            logger.debug("Skipping recording of empty token usage");
            return;
        }

        ConversationTokenUsage entity = ConversationTokenUsage.create(
                tenantId,
                conversationId,
                usage,
                modelName
        );

        repository.save(entity);

        logger.info("Token usage recorded for tenant {} - prompt: {}, completion: {}, total: {}",
                tenantId.value(),
                usage.promptTokens(),
                usage.completionTokens(),
                usage.totalTokens()
        );
    }

    /**
     * Gets aggregated usage statistics for a tenant since a specific time.
     * Useful for billing, quota management, and analytics.
     *
     * @param tenantId The tenant ID
     * @param since    The start time (inclusive)
     * @return Usage statistics
     */
    @Transactional(readOnly = true)
    public UsageStatistics getUsageStatistics(TenantId tenantId, Instant since) {
        UUID tenantUuid = tenantId.value();

        long totalTokens = repository.sumTokensByTenantSince(tenantUuid, since);
        long requestCount = repository.countRequestsByTenantSince(tenantUuid, since);
        long promptTokens = repository.sumPromptTokensByTenantSince(tenantUuid, since);
        long completionTokens = repository.sumCompletionTokensByTenantSince(tenantUuid, since);

        logger.debug("Usage statistics for tenant {} since {}: {} total tokens, {} requests",
                tenantId.value(), since, totalTokens, requestCount);

        return new UsageStatistics(
                totalTokens,
                promptTokens,
                completionTokens,
                requestCount
        );
    }

    /**
     * Value object containing aggregated usage statistics.
     *
     * @param totalTokens      Total tokens consumed
     * @param promptTokens     Total prompt tokens consumed
     * @param completionTokens Total completion tokens consumed
     * @param requestCount     Number of API requests made
     */
    public record UsageStatistics(
            long totalTokens,
            long promptTokens,
            long completionTokens,
            long requestCount
    ) {
        /**
         * Calculates average tokens per request.
         *
         * @return Average tokens per request, or 0 if no requests
         */
        public double averageTokensPerRequest() {
            return requestCount > 0 ? (double) totalTokens / requestCount : 0.0;
        }
    }
}
