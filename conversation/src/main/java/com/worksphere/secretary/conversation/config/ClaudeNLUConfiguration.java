package com.worksphere.secretary.conversation.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration for Claude NLU integration using Spring AI.
 * Uses Spring AI autoconfiguration for Anthropic Claude.
 * Configure via spring.ai.anthropic properties in application.yml.
 * <p>
 * The ChatModel bean is autoconfigured by Spring AI when the anthropic starter is on the classpath.
 */
@Configuration
@ConditionalOnProperty(name = "ai.claude.enabled", havingValue = "true")
public class ClaudeNLUConfiguration {
    // ChatModel is autoconfigured by Spring AI
}
