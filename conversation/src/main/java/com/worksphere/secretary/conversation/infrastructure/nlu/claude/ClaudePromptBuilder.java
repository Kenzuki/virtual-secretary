package com.worksphere.secretary.conversation.infrastructure.nlu.claude;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.worksphere.secretary.conversation.domain.model.ConversationContext;
import com.worksphere.secretary.conversation.domain.model.Turn;
import com.worksphere.secretary.tenant.domain.BusinessHours;
import com.worksphere.secretary.tenant.domain.ServiceDefinition;
import com.worksphere.secretary.tenant.domain.TenantConfiguration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Builds prompts for Claude API with tenant context injection.
 * Handles template loading, caching, and context formatting.
 */
@Component
public class ClaudePromptBuilder {

    private static final Logger logger = LoggerFactory.getLogger(ClaudePromptBuilder.class);

    private static final String SYSTEM_PROMPT_PATH = "prompts/nlu-system-prompt.txt";
    private static final String USER_PROMPT_PATH = "prompts/nlu-user-prompt.txt";

    private final Map<String, String> templateCache = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper;

    public ClaudePromptBuilder(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * Builds a complete prompt for Claude API with system and user messages.
     *
     * @param transcript the user's utterance
     * @param context the conversation context
     * @param tenant the tenant configuration
     * @return a Prompt ready for Claude API
     */
    public Prompt buildPrompt(
            String transcript,
            ConversationContext context,
            TenantConfiguration tenant
    ) {
        Message systemMessage = buildSystemMessage(tenant);
        Message userMessage = buildUserMessage(transcript, context);
        return new Prompt(List.of(systemMessage, userMessage));
    }

    /**
     * Builds the system message with tenant-specific context.
     * Supports custom system prompts with {default_template} placeholder.
     */
    private Message buildSystemMessage(TenantConfiguration tenant) {
        String defaultTemplate = loadTemplate(SYSTEM_PROMPT_PATH);
        String customPrompt = tenant.getCustomSystemPrompt();

        // Determine base template
        String baseTemplate;
        if (customPrompt != null && !customPrompt.isBlank()) {
            // Handle {default_template} placeholder
            if (customPrompt.contains("{default_template}")) {
                // Populate default template first, then replace placeholder
                String populatedDefault = substituteVariables(defaultTemplate, tenant);
                baseTemplate = customPrompt.replace("{default_template}", populatedDefault);
            } else {
                // Prepend custom to default
                baseTemplate = customPrompt + "\n\n" + defaultTemplate;
            }
        } else {
            // No custom prompt, use default only
            baseTemplate = defaultTemplate;
        }

        // Substitute all variables
        String finalPrompt = substituteVariables(baseTemplate, tenant);
        return new SystemMessage(finalPrompt);
    }

    /**
     * Builds just the system prompt text (without Message wrapper).
     * Useful for token counting before building the full prompt.
     */
    public String buildSystemPromptText(TenantConfiguration tenant) {
        String defaultTemplate = loadTemplate(SYSTEM_PROMPT_PATH);
        String customPrompt = tenant.getCustomSystemPrompt();

        // Determine base template (same logic as buildSystemMessage)
        String baseTemplate;
        if (customPrompt != null && !customPrompt.isBlank()) {
            if (customPrompt.contains("{default_template}")) {
                String populatedDefault = substituteVariables(defaultTemplate, tenant);
                baseTemplate = customPrompt.replace("{default_template}", populatedDefault);
            } else {
                baseTemplate = customPrompt + "\n\n" + defaultTemplate;
            }
        } else {
            baseTemplate = defaultTemplate;
        }

        return substituteVariables(baseTemplate, tenant);
    }

    /**
     * Substitutes all variables in the template with tenant-specific values.
     */
    private String substituteVariables(String template, TenantConfiguration tenant) {
        return template
                .replace("{company_name}", sanitizeForPrompt(tenant.getCompanyName()))
                .replace("{business_hours}", formatBusinessHours(tenant.getBusinessHours()))
                .replace("{services}", formatServices(tenant.getActiveServices()))
                .replace("{faq_entries}", formatFaqEntries(tenant.getFaqEntries()));
    }

    /**
     * Builds the user message with conversation history and current utterance.
     */
    private Message buildUserMessage(String transcript, ConversationContext context) {
        String template = loadTemplate(USER_PROMPT_PATH);

        String prompt = template
                .replace("{conversation_history}", formatConversationHistory(context.getRecentTurns()))
                .replace("{accumulated_slots}", formatSlots(context.getAccumulatedSlots().asMap()))
                .replace("{current_intent}", formatIntent(context.getCurrentIntent()))
                .replace("{transcript}", transcript);

        return new UserMessage(prompt);
    }

    /**
     * Formats conversation history as alternating user/assistant messages.
     */
    private String formatConversationHistory(List<Turn> turns) {
        if (turns.isEmpty()) {
            return "(No previous conversation)";
        }

        return turns.stream()
                .map(turn -> {
                    String role = turn.isUser() ? "User" : "Assistant";
                    return role + ": " + sanitizeForPrompt(turn.getContent());
                })
                .collect(Collectors.joining("\n"));
    }

    /**
     * Formats business hours in a readable format.
     * Example: "Monday: 9:00-17:00, Tuesday: 9:00-17:00, Wednesday: Closed"
     */
    private String formatBusinessHours(List<BusinessHours> hours) {
        if (hours.isEmpty()) {
            return "(Not specified)";
        }

        return hours.stream()
                .map(bh -> {
                    String day = formatDayOfWeek(bh.getDayOfWeek());
                    if (bh.isClosed()) {
                        return day + ": Closed";
                    }
                    return String.format("%s: %s-%s",
                            day,
                            bh.getOpenTime().toString(),
                            bh.getCloseTime().toString());
                })
                .collect(Collectors.joining(", "));
    }

    /**
     * Formats day of week in Polish.
     */
    private String formatDayOfWeek(DayOfWeek day) {
        return day.getDisplayName(TextStyle.FULL, Locale.of("pl", "PL"));
    }

    /**
     * Formats services as a bulleted list.
     * Example: "- Haircut (30 min, 50.00 PLN)\n- Consultation (45 min)"
     */
    private String formatServices(List<ServiceDefinition> services) {
        if (services.isEmpty()) {
            return "(No services configured)";
        }

        return services.stream()
                .map(service -> {
                    StringBuilder sb = new StringBuilder("- ");
                    sb.append(sanitizeForPrompt(service.getName()));
                    sb.append(" (").append(service.getDurationMinutes()).append(" min");

                    BigDecimal price = service.getPrice();
                    if (price != null) {
                        sb.append(", ").append(price).append(" PLN");
                    }

                    sb.append(")");

                    if (service.getDescription() != null && !service.getDescription().isBlank()) {
                        sb.append(": ").append(sanitizeForPrompt(service.getDescription()));
                    }

                    return sb.toString();
                })
                .collect(Collectors.joining("\n"));
    }

    /**
     * Formats FAQ entries as question-answer pairs.
     * Example: "Q: What are your hours?\nA: We're open 9-5 Mon-Fri"
     */
    private String formatFaqEntries(Map<String, String> faqEntries) {
        if (faqEntries.isEmpty()) {
            return "(No FAQ entries)";
        }

        return faqEntries.entrySet().stream()
                .map(entry -> String.format("Q: %s\nA: %s",
                        sanitizeForPrompt(entry.getKey()),
                        sanitizeForPrompt(entry.getValue())))
                .collect(Collectors.joining("\n\n"));
    }

    /**
     * Formats accumulated slots as JSON string.
     */
    private String formatSlots(Map<String, String> slots) {
        if (slots.isEmpty()) {
            return "{}";
        }

        try {
            return objectMapper.writeValueAsString(slots);
        } catch (JsonProcessingException e) {
            logger.warn("Failed to serialize slots to JSON: {}", e.getMessage());
            return slots.toString();
        }
    }

    /**
     * Formats current intent, or returns NONE if null.
     */
    private String formatIntent(com.worksphere.secretary.conversation.domain.model.Intent intent) {
        if (intent == null) {
            return "NONE";
        }
        return intent.getType().name();
    }

    /**
     * Loads a prompt template from classpath, with caching.
     */
    private String loadTemplate(String path) {
        return templateCache.computeIfAbsent(path, this::readTemplateFromClasspath);
    }

    /**
     * Reads template file from classpath.
     */
    private String readTemplateFromClasspath(String path) {
        try {
            ClassPathResource resource = new ClassPathResource(path);
            byte[] bytes = resource.getInputStream().readAllBytes();
            return new String(bytes, StandardCharsets.UTF_8);
        } catch (IOException e) {
            logger.error("Failed to load prompt template from {}: {}", path, e.getMessage());
            throw new IllegalStateException("Failed to load prompt template: " + path, e);
        }
    }

    /**
     * Escapes characters that could break XML structural delimiters in prompts,
     * neutralizing prompt injection via tenant-controlled free text.
     * Null input is treated as an empty string.
     */
    private String sanitizeForPrompt(String input) {
        if (input == null) {
            return "";
        }
        return input
                .replace("&", "&amp;")   // Must be first
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }
}
