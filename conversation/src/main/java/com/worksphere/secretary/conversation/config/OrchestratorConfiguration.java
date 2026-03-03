package com.worksphere.secretary.conversation.config;

import com.worksphere.secretary.conversation.domain.service.*;
import com.worksphere.secretary.conversation.domain.service.nlu.NaturalLanguageUnderstanding;
import com.worksphere.secretary.conversation.infrastructure.nlu.StubNaturalLanguageUnderstanding;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Spring configuration for conversation orchestration components.
 */
@Configuration
public class OrchestratorConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public SlotFillingEngine slotFillingEngine() {
        return new DefaultSlotFillingEngine();
    }

    @Bean
    @ConditionalOnMissingBean
    public ClarificationStrategy clarificationStrategy(ConversationMessageProperties messages) {
        return new DefaultClarificationStrategy(messages);
    }

    @Bean
    @ConditionalOnMissingBean
    public ConversationOrchestrator conversationOrchestrator(
        SlotFillingEngine slotFillingEngine,
        ClarificationStrategy clarificationStrategy,
        SlotValidator slotValidator,
        ConversationProperties conversationProperties,
        ConversationMessageProperties messages
    ) {
        return new DefaultConversationOrchestrator(
            slotFillingEngine,
            clarificationStrategy,
            slotValidator,
            conversationProperties,
            messages
        );
    }

    /**
     * Provides stub NLU implementation for Stage 5.3.
     * <p>
     * In Stage 6, this will be replaced with actual LLM integration
     * (OpenAI/Anthropic) via a different configuration or profile.
     */
    @Bean
    @ConditionalOnMissingBean
    public NaturalLanguageUnderstanding naturalLanguageUnderstanding() {
        return new StubNaturalLanguageUnderstanding();
    }
}
