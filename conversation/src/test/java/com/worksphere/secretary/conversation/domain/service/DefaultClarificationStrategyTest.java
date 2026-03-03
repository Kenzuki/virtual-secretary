package com.worksphere.secretary.conversation.domain.service;

import com.worksphere.secretary.conversation.config.ConversationMessageProperties;
import com.worksphere.secretary.conversation.domain.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DefaultClarificationStrategyTest {

    private DefaultClarificationStrategy strategy;

    @BeforeEach
    void setUp() {
        strategy = new DefaultClarificationStrategy(ConversationMessageProperties.withDefaults());
    }

    @Test
    @DisplayName("Should generate clarification for missing CUSTOMER_NAME slot")
    void testGenerateSlotClarification_CustomerName() {
        // Given
        Intent intent = Intent.of(IntentType.BOOK_APPOINTMENT);
        ConversationContext context = ConversationContext.of(List.of(), ConversationSlot.empty(), intent);

        // When
        ClarificationPrompt prompt = strategy.generateSlotClarification(
            ConversationSlot.CUSTOMER_NAME,
            intent,
            context
        );

        // Then
        assertThat(prompt.question()).isEqualTo("Jak mam się do Pana/Pani zwracać?");
        assertThat(prompt.reason()).isEqualTo("missing_slot");
        assertThat(prompt.context()).isEqualTo(ConversationSlot.CUSTOMER_NAME);
        assertThat(prompt.suggestedNext()).isEqualTo("continue_slot_filling");
    }

    @Test
    @DisplayName("Should generate clarification for missing CUSTOMER_PHONE slot")
    void testGenerateSlotClarification_CustomerPhone() {
        // Given
        Intent intent = Intent.of(IntentType.BOOK_APPOINTMENT);
        ConversationContext context = ConversationContext.of(List.of(), ConversationSlot.empty(), intent);

        // When
        ClarificationPrompt prompt = strategy.generateSlotClarification(
            ConversationSlot.CUSTOMER_PHONE,
            intent,
            context
        );

        // Then
        assertThat(prompt.question()).isEqualTo("Jaki numer telefonu mam wpisać?");
        assertThat(prompt.reason()).isEqualTo("missing_slot");
    }

    @Test
    @DisplayName("Should generate clarification for missing SERVICE_TYPE slot")
    void testGenerateSlotClarification_ServiceType() {
        // Given
        Intent intent = Intent.of(IntentType.BOOK_APPOINTMENT);
        ConversationContext context = ConversationContext.of(List.of(), ConversationSlot.empty(), intent);

        // When
        ClarificationPrompt prompt = strategy.generateSlotClarification(
            ConversationSlot.SERVICE_TYPE,
            intent,
            context
        );

        // Then
        assertThat(prompt.question()).isEqualTo("Jakiego rodzaju usługa Pana/Panią interesuje?");
        assertThat(prompt.reason()).isEqualTo("missing_slot");
    }

    @Test
    @DisplayName("Should generate clarification for missing DATETIME_ISO slot")
    void testGenerateSlotClarification_DateTime() {
        // Given
        Intent intent = Intent.of(IntentType.BOOK_APPOINTMENT);
        ConversationContext context = ConversationContext.of(List.of(), ConversationSlot.empty(), intent);

        // When
        ClarificationPrompt prompt = strategy.generateSlotClarification(
            ConversationSlot.DATETIME_ISO,
            intent,
            context
        );

        // Then
        assertThat(prompt.question()).isEqualTo("Na kiedy chce Pan/Pani umówić wizytę?");
        assertThat(prompt.reason()).isEqualTo("missing_slot");
    }

    @Test
    @DisplayName("Should generate clarification for unknown slot")
    void testGenerateSlotClarification_UnknownSlot() {
        // Given
        Intent intent = Intent.of(IntentType.BOOK_APPOINTMENT);
        ConversationContext context = ConversationContext.of(List.of(), ConversationSlot.empty(), intent);

        // When
        ClarificationPrompt prompt = strategy.generateSlotClarification(
            "unknown_slot",
            intent,
            context
        );

        // Then
        assertThat(prompt.question()).contains("Czy może Pan/Pani podać unknown slot");
        assertThat(prompt.reason()).isEqualTo("missing_slot");
    }

    @Test
    @DisplayName("Should generate intent clarification when no intents provided")
    void testGenerateIntentClarification_EmptyList() {
        // Given
        List<Intent> possibleIntents = List.of();
        Confidence confidence = Confidence.of(0.3);

        // When
        ClarificationPrompt prompt = strategy.generateIntentClarification(possibleIntents, confidence);

        // Then
        assertThat(prompt.question()).contains("Przepraszam, nie zrozumiałem");
        assertThat(prompt.question()).contains("Jak mogę pomóc");
        assertThat(prompt.reason()).isEqualTo("low_confidence");
    }

    @Test
    @DisplayName("Should generate intent clarification for single intent")
    void testGenerateIntentClarification_SingleIntent() {
        // Given
        List<Intent> possibleIntents = List.of(Intent.of(IntentType.BOOK_APPOINTMENT));
        Confidence confidence = Confidence.of(0.4);

        // When
        ClarificationPrompt prompt = strategy.generateIntentClarification(possibleIntents, confidence);

        // Then
        assertThat(prompt.question()).contains("umówić wizytę");
        assertThat(prompt.question()).contains("Czy dobrze rozumiem?");
        assertThat(prompt.reason()).isEqualTo("low_confidence");
    }

    @Test
    @DisplayName("Should generate intent clarification for multiple intents")
    void testGenerateIntentClarification_MultipleIntents() {
        // Given
        List<Intent> possibleIntents = List.of(
            Intent.of(IntentType.BOOK_APPOINTMENT),
            Intent.of(IntentType.RESCHEDULE)
        );
        Confidence confidence = Confidence.of(0.4);

        // When
        ClarificationPrompt prompt = strategy.generateIntentClarification(possibleIntents, confidence);

        // Then
        assertThat(prompt.question()).contains("umówić, przełożyć czy odwołać wizytę");
        assertThat(prompt.reason()).isEqualTo("low_confidence");
    }

    @Test
    @DisplayName("Should generate validation clarification for invalid phone")
    void testGenerateValidationClarification_InvalidPhone() {
        // When
        ClarificationPrompt prompt = strategy.generateValidationClarification(
            ConversationSlot.CUSTOMER_PHONE,
            "abc123",
            "Invalid phone format"
        );

        // Then
        assertThat(prompt.question()).contains("abc123");
        assertThat(prompt.question()).contains("to nieprawidłowy numer telefonu");
        assertThat(prompt.question()).contains("555-1234");
        assertThat(prompt.reason()).isEqualTo("validation_error");
        assertThat(prompt.context()).contains("customer_phone");
        assertThat(prompt.context()).contains("abc123");
    }

    @Test
    @DisplayName("Should generate validation clarification for invalid email")
    void testGenerateValidationClarification_InvalidEmail() {
        // When
        ClarificationPrompt prompt = strategy.generateValidationClarification(
            ConversationSlot.CUSTOMER_EMAIL,
            "notanemail",
            "Invalid email format"
        );

        // Then
        assertThat(prompt.question()).contains("notanemail");
        assertThat(prompt.question()).contains("to nieprawidłowy adres e-mail");
        assertThat(prompt.reason()).isEqualTo("validation_error");
    }

    @Test
    @DisplayName("Should generate validation clarification for invalid datetime")
    void testGenerateValidationClarification_InvalidDateTime() {
        // When
        ClarificationPrompt prompt = strategy.generateValidationClarification(
            ConversationSlot.DATETIME_ISO,
            "sometime next week",
            "Cannot parse date"
        );

        // Then
        assertThat(prompt.question()).contains("nie rozumiem podanej daty i godziny");
        assertThat(prompt.question()).contains("jutro o 14:00");
        assertThat(prompt.reason()).isEqualTo("validation_error");
    }

    @Test
    @DisplayName("Should generate generic validation clarification for unknown slot")
    void testGenerateValidationClarification_GenericSlot() {
        // When
        ClarificationPrompt prompt = strategy.generateValidationClarification(
            "some_slot",
            "invalid_value",
            "Value is invalid"
        );

        // Then
        assertThat(prompt.question()).contains("invalid_value");
        assertThat(prompt.question()).contains("jest nieprawidłowa dla pola some slot");
        assertThat(prompt.question()).contains("Value is invalid");
        assertThat(prompt.reason()).isEqualTo("validation_error");
    }
}
