package com.worksphere.secretary.conversation.domain.service.nlu;

import com.worksphere.secretary.conversation.domain.model.ConversationContext;
import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;

/**
 * Domain service interface for Natural Language Understanding.
 * <p>
 * This abstraction allows for different NLU implementations (stub, OpenAI, Anthropic, etc.)
 * to be used interchangeably. In Stage 5.3, a stub rule-based implementation is used.
 * In Stage 6, this will be replaced with actual LLM integration.
 */
public interface NaturalLanguageUnderstanding {

    /**
     * Analyzes a user's transcript to extract intent, slots, and generate a response.
     *
     * @param transcript the user's spoken/typed input
     * @param context    the conversation context (recent turns, accumulated slots)
     * @param tenantId   the tenant identifier for tenant-specific configuration
     * @return a Result containing the NLUResult or an error
     */
    Result<NLUResult> analyze(String transcript, ConversationContext context, TenantId tenantId);
}
