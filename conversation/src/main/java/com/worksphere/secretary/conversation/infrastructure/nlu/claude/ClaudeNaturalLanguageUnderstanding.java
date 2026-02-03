package com.worksphere.secretary.conversation.infrastructure.nlu.claude;

import com.worksphere.secretary.conversation.domain.model.Confidence;
import com.worksphere.secretary.conversation.domain.model.ConversationContext;
import com.worksphere.secretary.conversation.domain.model.Intent;
import com.worksphere.secretary.conversation.domain.model.IntentType;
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

/**
 * Claude API implementation of Natural Language Understanding.
 * Uses Spring AI with Anthropic Claude for intent recognition and slot extraction.
 */
@Service
@Primary
@ConditionalOnProperty(name = "ai.claude.enabled", havingValue = "true")
public class ClaudeNaturalLanguageUnderstanding implements NaturalLanguageUnderstanding {

    private static final Logger logger = LoggerFactory.getLogger(ClaudeNaturalLanguageUnderstanding.class);

    private final ChatModel chatModel;
    private final ClaudePromptBuilder promptBuilder;
    private final ClaudeResponseParser responseParser;
    private final TenantRepository tenantRepository;

    public ClaudeNaturalLanguageUnderstanding(
            ChatModel chatModel,
            ClaudePromptBuilder promptBuilder,
            ClaudeResponseParser responseParser,
            TenantRepository tenantRepository
    ) {
        this.chatModel = chatModel;
        this.promptBuilder = promptBuilder;
        this.responseParser = responseParser;
        this.tenantRepository = tenantRepository;
    }

    @Override
    public Result<NLUResult> analyze(String transcript, ConversationContext context, TenantId tenantId) {
        logger.info("Analyzing transcript for tenant {}: '{}'", tenantId.value(),
                transcript.substring(0, Math.min(50, transcript.length())));

        try {
            // 1. Load tenant configuration
            TenantConfiguration tenant = tenantRepository.findById(tenantId.value())
                    .orElseThrow(() -> new IllegalArgumentException("Tenant not found: " + tenantId));

            // 2. Build prompt with tenant context
            Prompt prompt = promptBuilder.buildPrompt(transcript, context, tenant);

            // 3. Call Claude API
            logger.debug("Calling Claude API for tenant {}", tenantId.value());
            ChatResponse response = chatModel.call(prompt);

            // 4. Parse response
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
     * Creates a fallback result when Claude API fails.
     * Returns UNKNOWN intent with low confidence and Polish error message.
     */
    private Result<NLUResult> createFallbackResult(Exception cause) {
        logger.info("Returning fallback result due to error: {}", cause.getMessage());

        NLUResult fallback = NLUResult.withResponse(
                Intent.of(IntentType.UNKNOWN),
                Collections.emptyMap(),
                Confidence.of(0.1),
                "Przepraszam, wystąpił problem. Czy możesz powtórzyć?"
        );

        return Result.success(fallback);
    }
}
