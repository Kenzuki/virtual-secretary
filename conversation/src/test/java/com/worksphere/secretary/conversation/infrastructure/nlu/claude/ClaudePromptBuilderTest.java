package com.worksphere.secretary.conversation.infrastructure.nlu.claude;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.worksphere.secretary.conversation.domain.model.*;
import com.worksphere.secretary.tenant.domain.BusinessHours;
import com.worksphere.secretary.tenant.domain.ServiceDefinition;
import com.worksphere.secretary.tenant.domain.TenantConfiguration;
import com.worksphere.secretary.domain.common.TenantId;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.prompt.Prompt;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class ClaudePromptBuilderTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final TenantConfiguration testTenant = createTestTenant();

    private final ClaudePromptBuilder promptBuilder = new ClaudePromptBuilder(objectMapper);

    @Test
    void buildPrompt_shouldIncludeTenantCompanyName() {
        ConversationContext context = ConversationContext.of(
                Collections.emptyList(),
                ConversationSlot.empty(),
                null
        );

        Prompt prompt = promptBuilder.buildPrompt("Hello", context, testTenant);

        String systemMessage = prompt.getInstructions().getFirst().getText();
        assertNotNull(systemMessage);
        assertTrue(systemMessage.contains("Test Company"),
                "System message should include company name");
    }

    @Test
    void buildPrompt_shouldFormatBusinessHoursCorrectly() {
        ConversationContext context = ConversationContext.of(
                Collections.emptyList(),
                ConversationSlot.empty(),
                null
        );

        Prompt prompt = promptBuilder.buildPrompt("Hello", context, testTenant);

        String systemMessage = prompt.getInstructions().getFirst().getText();

        assertNotNull(systemMessage);
        assertTrue(systemMessage.contains("9:00") || systemMessage.contains("09:00"),
                "System message should include business hours");
        assertTrue(systemMessage.contains("17:00"),
                "System message should include closing time");
    }

    @Test
    void buildPrompt_shouldFormatServicesWithDuration() {
        ConversationContext context = ConversationContext.of(
                Collections.emptyList(),
                ConversationSlot.empty(),
                null
        );

        Prompt prompt = promptBuilder.buildPrompt("Hello", context, testTenant);

        String systemMessage = prompt.getInstructions().getFirst().getText();

        assertNotNull(systemMessage);
        assertTrue(systemMessage.contains("Test Service"),
                "System message should include service name");
        assertTrue(systemMessage.contains("30 min"),
                "System message should include service duration");
    }

    @Test
    void buildPrompt_shouldFormatServicesWithPrice() {
        ServiceDefinition serviceWithPrice = ServiceDefinition.create(
                testTenant.getTenantId().value(),
                "Paid Service",
                "Service with price",
                60,
                new BigDecimal("99.99")
        );
        testTenant.addService(serviceWithPrice);

        ConversationContext context = ConversationContext.of(
                Collections.emptyList(),
                ConversationSlot.empty(),
                null
        );

        Prompt prompt = promptBuilder.buildPrompt("Hello", context, testTenant);

        String systemMessage = prompt.getInstructions().getFirst().getText();

        assertNotNull(systemMessage);
        assertTrue(systemMessage.contains("99.99"),
                "System message should include service price");
        assertTrue(systemMessage.contains("PLN"),
                "System message should include currency");
    }

    @Test
    void buildPrompt_shouldFormatFaqEntries() {
        testTenant.addFaqEntry("What are your hours?", "We're open 9-5 Mon-Fri");

        ConversationContext context = ConversationContext.of(
                Collections.emptyList(),
                ConversationSlot.empty(),
                null
        );

        Prompt prompt = promptBuilder.buildPrompt("Hello", context, testTenant);

        String systemMessage = prompt.getInstructions().getFirst().getText();

        assertNotNull(systemMessage);
        assertTrue(systemMessage.contains("What are your hours?"),
                "System message should include FAQ question");
        assertTrue(systemMessage.contains("We're open 9-5 Mon-Fri"),
                "System message should include FAQ answer");
    }

    @Test
    void buildPrompt_shouldIncludeTranscriptInUserMessage() {
        ConversationContext context = ConversationContext.of(
                Collections.emptyList(),
                ConversationSlot.empty(),
                null
        );

        String transcript = "I want to book an appointment";
        Prompt prompt = promptBuilder.buildPrompt(transcript, context, testTenant);

        String userMessage = prompt.getInstructions().get(1).getText();

        assertNotNull(userMessage);
        assertTrue(userMessage.contains(transcript),
                "User message should include transcript");
    }

    @Test
    void buildPrompt_shouldFormatConversationHistory() {
        List<Turn> turns = Arrays.asList(
                Turn.user(UUID.randomUUID(), testTenant.getTenantId().value(), 1,
                        "Hello", Intent.of(IntentType.GREETING), Collections.emptyMap(), Confidence.high()),
                Turn.assistant(UUID.randomUUID(), testTenant.getTenantId().value(), 2,
                        "Hello! How can I help?")
        );

        ConversationContext context = ConversationContext.of(
                turns,
                ConversationSlot.empty(),
                Intent.of(IntentType.GREETING)
        );

        Prompt prompt = promptBuilder.buildPrompt("I need an appointment", context, testTenant);

        String userMessage = prompt.getInstructions().get(1).getText();

        assertNotNull(userMessage);
        assertTrue(userMessage.contains("User: Hello"),
                "User message should include conversation history with user label");
        assertTrue(userMessage.contains("Assistant: Hello! How can I help?"),
                "User message should include conversation history with assistant label");
    }

    @Test
    void buildPrompt_shouldFormatAccumulatedSlots() {
        Map<String, String> slots = new HashMap<>();
        slots.put("customer_name", "Jan Kowalski");
        slots.put("service_type", "Haircut");

        ConversationContext context = ConversationContext.of(
                Collections.emptyList(),
                ConversationSlot.of(slots),
                Intent.of(IntentType.BOOK_APPOINTMENT)
        );

        Prompt prompt = promptBuilder.buildPrompt("Tomorrow at 2pm", context, testTenant);

        String userMessage = prompt.getInstructions().get(1).getText();

        assertNotNull(userMessage);
        assertTrue(userMessage.contains("customer_name"),
                "User message should include slot keys");
        assertTrue(userMessage.contains("Jan Kowalski"),
                "User message should include slot values");
    }

    @Test
    void buildPrompt_shouldFormatCurrentIntent() {
        ConversationContext context = ConversationContext.of(
                Collections.emptyList(),
                ConversationSlot.empty(),
                Intent.of(IntentType.BOOK_APPOINTMENT)
        );

        Prompt prompt = promptBuilder.buildPrompt("Tomorrow at 2pm", context, testTenant);

        String userMessage = prompt.getInstructions().get(1).getText();

        assertNotNull(userMessage);
        assertTrue(userMessage.contains("BOOK_APPOINTMENT"),
                "User message should include current intent");
    }

    @Test
    void buildPrompt_shouldHandleNullIntent() {
        ConversationContext context = ConversationContext.of(
                Collections.emptyList(),
                ConversationSlot.empty(),
                null
        );

        Prompt prompt = promptBuilder.buildPrompt("Hello", context, testTenant);

        String userMessage = prompt.getInstructions().get(1).getText();

        assertNotNull(userMessage);
        assertTrue(userMessage.contains("NONE"),
                "User message should show NONE for null intent");
    }

    @Test
    void buildPrompt_shouldHandleEmptyBusinessHours() {
        TenantConfiguration tenantNoHours = new TenantConfiguration(
                TenantId.of(UUID.randomUUID()),
                "Test Company"
        );

        ConversationContext context = ConversationContext.of(
                Collections.emptyList(),
                ConversationSlot.empty(),
                null
        );

        Prompt prompt = promptBuilder.buildPrompt("Hello", context, tenantNoHours);

        String systemMessage = prompt.getInstructions().getFirst().getText();

        assertNotNull(systemMessage);
        assertTrue(systemMessage.contains("(Not specified)"),
                "System message should indicate no business hours");
    }

    @Test
    void buildPrompt_shouldHandleEmptyServices() {
        TenantConfiguration tenantNoServices = new TenantConfiguration(
                TenantId.of(UUID.randomUUID()),
                "Test Company"
        );

        ConversationContext context = ConversationContext.of(
                Collections.emptyList(),
                ConversationSlot.empty(),
                null
        );

        Prompt prompt = promptBuilder.buildPrompt("Hello", context, tenantNoServices);

        String systemMessage = prompt.getInstructions().getFirst().getText();

        assertNotNull(systemMessage);
        assertTrue(systemMessage.contains("(No services configured)"),
                "System message should indicate no services");
    }

    @Test
    void buildPrompt_shouldCreateTwoMessages() {
        ConversationContext context = ConversationContext.of(
                Collections.emptyList(),
                ConversationSlot.empty(),
                null
        );

        Prompt prompt = promptBuilder.buildPrompt("Hello", context, testTenant);

        assertEquals(2, prompt.getInstructions().size(),
                "Prompt should contain exactly 2 messages (system + user)");
    }

    @Test
    void buildSystemPromptText_shouldUseDefaultWhenNoCustomPrompt() {
        String systemPromptText = promptBuilder.buildSystemPromptText(testTenant);

        assertNotNull(systemPromptText);
        assertTrue(systemPromptText.contains("Test Company"),
                "Should include company name from default template");
    }

    @Test
    void buildSystemPromptText_shouldPrependCustomPromptWithoutPlaceholder() {
        testTenant.setCustomSystemPrompt("You are a medical receptionist. Be professional.");

        String systemPromptText = promptBuilder.buildSystemPromptText(testTenant);

        assertNotNull(systemPromptText);
        assertTrue(systemPromptText.contains("You are a medical receptionist"),
                "Should include custom prompt");
        assertTrue(systemPromptText.contains("Test Company"),
                "Should still include default template content");
    }

    @Test
    void buildSystemPromptText_shouldReplacePlaceholderWithDefaultTemplate() {
        testTenant.setCustomSystemPrompt("CUSTOM START\n\n{default_template}\n\nCUSTOM END");

        String systemPromptText = promptBuilder.buildSystemPromptText(testTenant);

        assertNotNull(systemPromptText);
        assertTrue(systemPromptText.contains("CUSTOM START"),
                "Should include custom prefix");
        assertTrue(systemPromptText.contains("CUSTOM END"),
                "Should include custom suffix");
        assertTrue(systemPromptText.contains("Test Company"),
                "Should include populated default template");
        assertFalse(systemPromptText.contains("{default_template}"),
                "Should not contain literal placeholder");
    }

    @Test
    void buildSystemPromptText_shouldSubstituteAllVariablesInCustomPrompt() {
        testTenant.addFaqEntry("Test question?", "Test answer");
        testTenant.setCustomSystemPrompt(
                "Company: {company_name}, Hours: {business_hours}, Services: {services}, FAQ: {faq_entries}"
        );

        String systemPromptText = promptBuilder.buildSystemPromptText(testTenant);

        assertNotNull(systemPromptText);
        assertTrue(systemPromptText.contains("Test Company"),
                "Should substitute company_name");
        assertTrue(systemPromptText.contains("Test Service"),
                "Should substitute services");
        assertFalse(systemPromptText.contains("{company_name}"),
                "Should not contain variable placeholders");
        assertFalse(systemPromptText.contains("{services}"),
                "Should not contain variable placeholders");
    }

    @Test
    void buildSystemPromptText_shouldHandleNullCustomPrompt() {
        testTenant.setCustomSystemPrompt(null);

        String systemPromptText = promptBuilder.buildSystemPromptText(testTenant);

        assertNotNull(systemPromptText);
        assertTrue(systemPromptText.contains("Test Company"),
                "Should use default template");
    }

    @Test
    void buildSystemPromptText_shouldHandleBlankCustomPrompt() {
        testTenant.setCustomSystemPrompt("   ");

        String systemPromptText = promptBuilder.buildSystemPromptText(testTenant);

        assertNotNull(systemPromptText);
        assertTrue(systemPromptText.contains("Test Company"),
                "Should use default template for blank custom prompt");
    }

    private TenantConfiguration createTestTenant() {
        TenantConfiguration tenant = new TenantConfiguration(
                TenantId.of(UUID.randomUUID()),
                "Test Company"
        );

        // Add business hours
        BusinessHours monday = new BusinessHours(
                tenant.getTenantId().value(),
                DayOfWeek.MONDAY,
                LocalTime.of(9, 0),
                LocalTime.of(17, 0)
        );
        tenant.setBusinessHours(DayOfWeek.MONDAY, monday);

        // Add service
        ServiceDefinition service = ServiceDefinition.create(
                tenant.getTenantId().value(),
                "Test Service",
                "A test service",
                30
        );
        tenant.addService(service);

        return tenant;
    }
}
