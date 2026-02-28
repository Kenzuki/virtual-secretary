package com.worksphere.secretary.conversation.infrastructure.nlu;

import com.worksphere.secretary.conversation.domain.model.ConversationContext;
import com.worksphere.secretary.conversation.domain.model.ConversationSlot;
import com.worksphere.secretary.conversation.domain.model.IntentType;
import com.worksphere.secretary.conversation.domain.service.nlu.NLUResult;
import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class StubNaturalLanguageUnderstandingTest {

    private StubNaturalLanguageUnderstanding nlu;
    private TenantId tenantId;
    private ConversationContext emptyContext;

    @BeforeEach
    void setUp() {
        nlu = new StubNaturalLanguageUnderstanding();
        tenantId = TenantId.generate();
        emptyContext = ConversationContext.of(List.of(), ConversationSlot.empty(), null);
    }

    @Test
    @DisplayName("Should recognize BOOK_APPOINTMENT from 'book appointment' keywords")
    void testAnalyze_BookingKeywords() {
        // When
        Result<NLUResult> result = nlu.analyze("I want to book an appointment", emptyContext, tenantId);

        // Then
        assertThat(result.isSuccess()).isTrue();
        NLUResult nluResult = result.getValue().orElseThrow();
        assertThat(nluResult.intent().getType()).isEqualTo(IntentType.BOOK_APPOINTMENT);
        assertThat(nluResult.confidence().asDouble()).isEqualTo(0.7);
        assertThat(nluResult.extractedSlots()).isEmpty(); // Stub doesn't extract slots
    }

    @Test
    @DisplayName("Should recognize BOOK_APPOINTMENT from 'schedule' keywords")
    void testAnalyze_ScheduleKeywords() {
        // When
        Result<NLUResult> result = nlu.analyze("Can I schedule a booking?", emptyContext, tenantId);

        // Then
        assertThat(result.isSuccess()).isTrue();
        NLUResult nluResult = result.getValue().orElseThrow();
        assertThat(nluResult.intent().getType()).isEqualTo(IntentType.BOOK_APPOINTMENT);
    }

    @Test
    @DisplayName("Should recognize CANCEL from 'cancel' keywords")
    void testAnalyze_CancelKeywords() {
        // When
        Result<NLUResult> result = nlu.analyze("I need to cancel my appointment", emptyContext, tenantId);

        // Then
        assertThat(result.isSuccess()).isTrue();
        NLUResult nluResult = result.getValue().orElseThrow();
        assertThat(nluResult.intent().getType()).isEqualTo(IntentType.CANCEL);
        assertThat(nluResult.confidence().asDouble()).isEqualTo(0.7);
    }

    @Test
    @DisplayName("Should recognize RESCHEDULE from 'reschedule' keywords")
    void testAnalyze_RescheduleKeywords() {
        // When
        Result<NLUResult> result = nlu.analyze("Can I reschedule my appointment?", emptyContext, tenantId);

        // Then
        assertThat(result.isSuccess()).isTrue();
        NLUResult nluResult = result.getValue().orElseThrow();
        assertThat(nluResult.intent().getType()).isEqualTo(IntentType.RESCHEDULE);
        assertThat(nluResult.confidence().asDouble()).isEqualTo(0.7);
    }

    @Test
    @DisplayName("Should recognize GREETING from 'hello' keywords")
    void testAnalyze_GreetingKeywords() {
        // When
        Result<NLUResult> result = nlu.analyze("Hello, good morning!", emptyContext, tenantId);

        // Then
        assertThat(result.isSuccess()).isTrue();
        NLUResult nluResult = result.getValue().orElseThrow();
        assertThat(nluResult.intent().getType()).isEqualTo(IntentType.GREETING);
        assertThat(nluResult.confidence().asDouble()).isEqualTo(0.9); // High confidence for simple patterns
    }

    @Test
    @DisplayName("Should recognize GREETING from 'hi' keywords")
    void testAnalyze_HiKeywords() {
        // When
        Result<NLUResult> result = nlu.analyze("Hi there", emptyContext, tenantId);

        // Then
        assertThat(result.isSuccess()).isTrue();
        NLUResult nluResult = result.getValue().orElseThrow();
        assertThat(nluResult.intent().getType()).isEqualTo(IntentType.GREETING);
    }

    @Test
    @DisplayName("Should recognize GOODBYE from 'bye' keywords")
    void testAnalyze_GoodbyeKeywords() {
        // When
        Result<NLUResult> result = nlu.analyze("Goodbye, thanks!", emptyContext, tenantId);

        // Then
        assertThat(result.isSuccess()).isTrue();
        NLUResult nluResult = result.getValue().orElseThrow();
        assertThat(nluResult.intent().getType()).isEqualTo(IntentType.GOODBYE);
        assertThat(nluResult.confidence().asDouble()).isEqualTo(0.9);
    }

    @Test
    @DisplayName("Should recognize ESCALATE from 'speak to human' keywords")
    void testAnalyze_EscalateKeywords() {
        // When
        Result<NLUResult> result = nlu.analyze("I want to speak to a human", emptyContext, tenantId);

        // Then
        assertThat(result.isSuccess()).isTrue();
        NLUResult nluResult = result.getValue().orElseThrow();
        assertThat(nluResult.intent().getType()).isEqualTo(IntentType.ESCALATE);
        assertThat(nluResult.confidence().asDouble()).isEqualTo(0.7);
    }

    @Test
    @DisplayName("Should recognize INFO_QUERY from 'what are your hours' keywords")
    void testAnalyze_InfoQueryKeywords() {
        // When
        Result<NLUResult> result = nlu.analyze("What are your business hours?", emptyContext, tenantId);

        // Then
        assertThat(result.isSuccess()).isTrue();
        NLUResult nluResult = result.getValue().orElseThrow();
        assertThat(nluResult.intent().getType()).isEqualTo(IntentType.INFO_QUERY);
        assertThat(nluResult.confidence().asDouble()).isEqualTo(0.5); // Medium confidence
    }

    @Test
    @DisplayName("Should default to INFO_QUERY for unknown utterance")
    void testAnalyze_UnknownUtterance() {
        // When
        Result<NLUResult> result = nlu.analyze("Some random text that matches no patterns", emptyContext, tenantId);

        // Then
        assertThat(result.isSuccess()).isTrue();
        NLUResult nluResult = result.getValue().orElseThrow();
        assertThat(nluResult.intent().getType()).isEqualTo(IntentType.INFO_QUERY); // Default fallback
        assertThat(nluResult.confidence().asDouble()).isEqualTo(0.5);
    }

    @Test
    @DisplayName("Should fail for null transcript")
    void testAnalyze_NullTranscript() {
        // When
        Result<NLUResult> result = nlu.analyze(null, emptyContext, tenantId);

        // Then
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent();
        assertThat(result.getError().get()).contains("Transcript cannot be empty");
    }

    @Test
    @DisplayName("Should fail for empty transcript")
    void testAnalyze_EmptyTranscript() {
        // When
        Result<NLUResult> result = nlu.analyze("   ", emptyContext, tenantId);

        // Then
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent();
        assertThat(result.getError().get()).contains("Transcript cannot be empty");
    }

    @Test
    @DisplayName("Should return suggested response for recognized intents")
    void testAnalyze_SuggestedResponse() {
        // When
        Result<NLUResult> result = nlu.analyze("Hello", emptyContext, tenantId);

        // Then
        assertThat(result.isSuccess()).isTrue();
        NLUResult nluResult = result.getValue().orElseThrow();
        assertThat(nluResult.suggestedResponse()).isNotNull();
        assertThat(nluResult.suggestedResponse()).contains("Dzień dobry");
    }

    @Test
    @DisplayName("Should recognize GREETING from Polish 'cześć'")
    void testAnalyze_PolishGreeting() {
        Result<NLUResult> result = nlu.analyze("cześć", emptyContext, tenantId);

        assertThat(result.isSuccess()).isTrue();
        NLUResult nluResult = result.getValue().orElseThrow();
        assertThat(nluResult.intent().getType()).isEqualTo(IntentType.GREETING);
        assertThat(nluResult.confidence().asDouble()).isEqualTo(0.9);
    }

    @Test
    @DisplayName("Should recognize GOODBYE from Polish 'do widzenia'")
    void testAnalyze_PolishGoodbye() {
        Result<NLUResult> result = nlu.analyze("do widzenia", emptyContext, tenantId);

        assertThat(result.isSuccess()).isTrue();
        NLUResult nluResult = result.getValue().orElseThrow();
        assertThat(nluResult.intent().getType()).isEqualTo(IntentType.GOODBYE);
        assertThat(nluResult.confidence().asDouble()).isEqualTo(0.9);
    }

    @Test
    @DisplayName("Should recognize BOOK_APPOINTMENT from Polish 'chcę się umówić na wizytę'")
    void testAnalyze_PolishBookAppointment() {
        Result<NLUResult> result = nlu.analyze("chcę się umówić na wizytę", emptyContext, tenantId);

        assertThat(result.isSuccess()).isTrue();
        NLUResult nluResult = result.getValue().orElseThrow();
        assertThat(nluResult.intent().getType()).isEqualTo(IntentType.BOOK_APPOINTMENT);
        assertThat(nluResult.confidence().asDouble()).isEqualTo(0.7);
    }

    @Test
    @DisplayName("Should recognize CANCEL from Polish 'chcę anulować wizytę'")
    void testAnalyze_PolishCancel() {
        Result<NLUResult> result = nlu.analyze("chcę anulować wizytę", emptyContext, tenantId);

        assertThat(result.isSuccess()).isTrue();
        NLUResult nluResult = result.getValue().orElseThrow();
        assertThat(nluResult.intent().getType()).isEqualTo(IntentType.CANCEL);
        assertThat(nluResult.confidence().asDouble()).isEqualTo(0.7);
    }

    @Test
    @DisplayName("Should recognize RESCHEDULE from Polish 'chcę przełożyć termin wizyty'")
    void testAnalyze_PolishReschedule() {
        Result<NLUResult> result = nlu.analyze("chcę przełożyć termin wizyty", emptyContext, tenantId);

        assertThat(result.isSuccess()).isTrue();
        NLUResult nluResult = result.getValue().orElseThrow();
        assertThat(nluResult.intent().getType()).isEqualTo(IntentType.RESCHEDULE);
        assertThat(nluResult.confidence().asDouble()).isEqualTo(0.7);
    }

    @Test
    @DisplayName("Should recognize ESCALATE from Polish 'proszę połącz mnie z konsultantem'")
    void testAnalyze_PolishEscalate() {
        Result<NLUResult> result = nlu.analyze("proszę połącz mnie z konsultantem", emptyContext, tenantId);

        assertThat(result.isSuccess()).isTrue();
        NLUResult nluResult = result.getValue().orElseThrow();
        assertThat(nluResult.intent().getType()).isEqualTo(IntentType.ESCALATE);
        assertThat(nluResult.confidence().asDouble()).isEqualTo(0.7);
    }

    @Test
    @DisplayName("Should recognize INFO_QUERY from Polish 'jakie są godziny otwarcia'")
    void testAnalyze_PolishInfoQuery() {
        Result<NLUResult> result = nlu.analyze("jakie są godziny otwarcia", emptyContext, tenantId);

        assertThat(result.isSuccess()).isTrue();
        NLUResult nluResult = result.getValue().orElseThrow();
        assertThat(nluResult.intent().getType()).isEqualTo(IntentType.INFO_QUERY);
        assertThat(nluResult.confidence().asDouble()).isEqualTo(0.5);
    }

    @Test
    @DisplayName("Should be case insensitive")
    void testAnalyze_CaseInsensitive() {
        // When
        Result<NLUResult> result1 = nlu.analyze("BOOK APPOINTMENT", emptyContext, tenantId);
        Result<NLUResult> result2 = nlu.analyze("book appointment", emptyContext, tenantId);
        Result<NLUResult> result3 = nlu.analyze("BoOk ApPoInTmEnT", emptyContext, tenantId);

        // Then
        assertThat(result1.getValue().orElseThrow().intent().getType()).isEqualTo(IntentType.BOOK_APPOINTMENT);
        assertThat(result2.getValue().orElseThrow().intent().getType()).isEqualTo(IntentType.BOOK_APPOINTMENT);
        assertThat(result3.getValue().orElseThrow().intent().getType()).isEqualTo(IntentType.BOOK_APPOINTMENT);
    }
}
