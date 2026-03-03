package com.worksphere.secretary.conversation.infrastructure.nlu.claude;

import com.worksphere.secretary.conversation.application.TokenUsageService;
import com.worksphere.secretary.conversation.config.ContextManagementProperties;
import com.worksphere.secretary.conversation.config.ConversationMessageProperties;
import com.worksphere.secretary.conversation.infrastructure.logging.LogMasker;
import com.worksphere.secretary.conversation.domain.model.*;
import com.worksphere.secretary.conversation.domain.service.nlu.NLUResult;
import com.worksphere.secretary.conversation.domain.service.nlu.NaturalLanguageUnderstanding;
import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.tenant.domain.TenantConfiguration;
import com.worksphere.secretary.tenant.infrastructure.persistence.TenantRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;

/**
 * Claude API implementation of Natural Language Understanding.
 * Uses Spring AI with Anthropic Claude for intent recognition and slot extraction.
 */
@Service
@Primary
@ConditionalOnProperty(name = "ai.claude.enabled", havingValue = "true")
public class ClaudeNaturalLanguageUnderstanding implements NaturalLanguageUnderstanding {

    private static final Logger logger = LoggerFactory.getLogger(ClaudeNaturalLanguageUnderstanding.class);
    private static final String MODEL_NAME = "claude-3-5-sonnet-20241022";

    private final ChatModel chatModel;
    private final ClaudePromptBuilder promptBuilder;
    private final ClaudeResponseParser responseParser;
    private final TenantRepository tenantRepository;
    private final ClaudeTokenCounter tokenCounter;
    private final ClaudeContextTruncator contextTruncator;
    private final TokenUsageService tokenUsageService;
    private final ContextManagementProperties properties;
    private final ConversationMessageProperties messages;

    public ClaudeNaturalLanguageUnderstanding(
            ChatModel chatModel,
            ClaudePromptBuilder promptBuilder,
            ClaudeResponseParser responseParser,
            TenantRepository tenantRepository,
            ClaudeTokenCounter tokenCounter,
            ClaudeContextTruncator contextTruncator,
            TokenUsageService tokenUsageService,
            ContextManagementProperties properties,
            ConversationMessageProperties messages
    ) {
        this.chatModel = chatModel;
        this.promptBuilder = promptBuilder;
        this.responseParser = responseParser;
        this.tenantRepository = tenantRepository;
        this.tokenCounter = tokenCounter;
        this.contextTruncator = contextTruncator;
        this.tokenUsageService = tokenUsageService;
        this.properties = properties;
        this.messages = messages;
    }

    @Override
    public Result<NLUResult> analyze(String transcript, ConversationContext context, TenantId tenantId) {
        logger.debug("Analyzing transcript for tenant {}: '{}'", tenantId.value(),
                LogMasker.maskTranscript(transcript));

        // Extract conversation ID from the last turn if available
        ConversationId conversationId = null;
        Turn lastTurn = context.getLastUserTurn();
        if (lastTurn != null) {
            conversationId = ConversationId.of(lastTurn.getConversationId());
        }

        try {
            // 1. Load tenant configuration
            TenantConfiguration tenant = tenantRepository.findById(tenantId.value())
                    .orElseThrow(() -> new IllegalArgumentException("Tenant not found: " + tenantId));

            // 2. Build prompt with tenant context
            Prompt prompt = promptBuilder.buildPrompt(transcript, context, tenant);

            // 3. Token estimation and truncation
            if (properties.isEnableTruncation()) {
                prompt = applyContextTruncation(prompt, transcript, context, tenant);
            }

            // 4. Estimate tokens before API call
            int estimatedTokens = tokenCounter.estimatePromptTokens(prompt);
            logger.debug("Estimated prompt tokens: {}", estimatedTokens);

            if (tokenCounter.exceedsLimit(estimatedTokens)) {
                logger.warn("Prompt tokens ({}) exceed limit ({}). This may cause API errors.",
                        estimatedTokens, ClaudeTokenCounter.MAX_INPUT_TOKENS);
            }

            // 5. Call Claude API
            logger.debug("Calling Claude API for tenant {}", tenantId.value());
            ChatResponse response = chatModel.call(prompt);

            // 6. Extract and record actual token usage
            if (properties.isEnableTracking()) {
                TokenUsage usage = tokenCounter.extractUsage(response);
                tokenUsageService.recordUsage(tenantId, conversationId, usage, MODEL_NAME);

                logger.info("Token usage - prompt: {}, completion: {}, total: {}",
                        usage.promptTokens(),
                        usage.completionTokens(),
                        usage.totalTokens());
            }

            // 7. Parse response
            Result<NLUResult> result = responseParser.parse(response);

            if (result.isSuccess()) {
                NLUResult nluResult = result.getValue().orElseThrow();
                logger.info("Claude analysis successful - Intent: {}, Confidence: {}, Slots: {}",
                        nluResult.intent().getType(),
                        nluResult.confidence().asDouble(),
                        nluResult.extractedSlots().size());
            } else {
                logger.warn("Claude analysis failed: {}", result.getError().orElse("Unknown error"));
            }

            return result;

        } catch (IllegalArgumentException e) {
            logger.error("Invalid tenant: {}", e.getMessage());
            return Result.failure("Invalid tenant: " + e.getMessage());

        } catch (Exception e) {
            logger.error("Claude API call failed for tenant {}: {}", tenantId, e.getMessage(), e);
            return createFallbackResult(e);
        }
    }

    /**
     * Applies context truncation if the prompt exceeds token budget.
     * Rebuilds the prompt with truncated conversation history.
     */
    private Prompt applyContextTruncation(
            Prompt originalPrompt,
            String transcript,
            ConversationContext context,
            TenantConfiguration tenant
    ) {
        // Estimate tokens for immutable parts
        String systemPromptText = promptBuilder.buildSystemPromptText(tenant);
        int systemTokens = tokenCounter.estimateTokens(systemPromptText);
        int userMessageTokens = tokenCounter.estimateTokens(transcript);
        int slotsTokens = tokenCounter.estimateTokens(context.getAccumulatedSlots().asMap().toString());

        // Calculate current total
        int estimatedTokens = tokenCounter.estimatePromptTokens(originalPrompt);
        int targetTokens = properties.getTargetTokenCount();

        if (estimatedTokens <= targetTokens) {
            logger.debug("No truncation needed. Current: {}, Target: {}", estimatedTokens, targetTokens);
            return originalPrompt;
        }

        // Truncate conversation history
        logger.info("Context truncation needed. Current: {}, Target: {}", estimatedTokens, targetTokens);

        List<Turn> originalTurns = context.getRecentTurns();
        List<Turn> truncatedTurns = contextTruncator.truncate(
                originalTurns,
                systemTokens,
                userMessageTokens,
                slotsTokens
        );

        logger.info("Context truncated: {} turns -> {} turns",
                originalTurns.size(),
                truncatedTurns.size());

        // Rebuild prompt with truncated history
        ConversationContext truncatedContext = createTruncatedContext(context, truncatedTurns);
        return promptBuilder.buildPrompt(transcript, truncatedContext, tenant);
    }

    /**
     * Creates a new ConversationContext with truncated turns but same other properties.
     */
    private ConversationContext createTruncatedContext(
            ConversationContext original,
            List<Turn> truncatedTurns
    ) {
        // Create new context with truncated turns
        return ConversationContext.of(
                truncatedTurns,
                original.getAccumulatedSlots(),
                original.getCurrentIntent()
        );
    }

    /**
     * Creates a fallback result when Claude API fails.
     * Returns UNKNOWN intent with low confidence and Polish error message.
     */
    private Result<NLUResult> createFallbackResult(Exception cause) {
        logger.info("Returning fallback result due to error: {}", cause.getMessage());

        NLUResult fallback = NLUResult.withResponse(
                Intent.of(IntentType.UNKNOWN),
                Collections.emptyMap(),
                Confidence.of(0.1),
                messages.nluApiFailureMessage()
        );

        return Result.success(fallback);
    }
}
