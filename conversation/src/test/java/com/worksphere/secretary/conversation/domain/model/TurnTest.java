package com.worksphere.secretary.conversation.domain.model;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class TurnTest {

    private static final UUID CONVERSATION_ID = UUID.randomUUID();
    private static final UUID TENANT_ID = UUID.randomUUID();

    @Test
    void shouldCreateUserTurn() {
        Intent intent = Intent.of(IntentType.BOOK_APPOINTMENT);
        Map<String, String> slots = Map.of("service_type", "haircut");
        Confidence confidence = Confidence.of(0.85);

        Turn turn = Turn.user(
                CONVERSATION_ID,
                TENANT_ID,
                1,
                "I'd like to book a haircut",
                intent,
                slots,
                confidence,
                Clock.systemDefaultZone()
        );

        assertThat(turn.getConversationId()).isEqualTo(CONVERSATION_ID);
        assertThat(turn.getTenantId()).isEqualTo(TENANT_ID);
        assertThat(turn.getSequenceNumber()).isEqualTo(1);
        assertThat(turn.getRole()).isEqualTo(TurnRole.USER);
        assertThat(turn.getContent()).isEqualTo("I'd like to book a haircut");
        assertThat(turn.getIntent()).isEqualTo(intent);
        assertThat(turn.getExtractedSlots()).containsEntry("service_type", "haircut");
        assertThat(turn.getConfidence()).isEqualTo(confidence);
        assertThat(turn.getTimestamp()).isNotNull();
        assertThat(turn.isUser()).isTrue();
        assertThat(turn.isAssistant()).isFalse();
    }

    @Test
    void shouldCreateUserTurnWithNullSlots() {
        Turn turn = Turn.user(
                CONVERSATION_ID,
                TENANT_ID,
                1,
                "Hello",
                Intent.of(IntentType.GREETING),
                null,
                Confidence.high(),
                Clock.systemDefaultZone()
        );

        assertThat(turn.getExtractedSlots()).isEmpty();
        assertThat(turn.hasExtractedSlots()).isFalse();
    }

    @Test
    void shouldCreateAssistantTurn() {
        Turn turn = Turn.assistant(
                CONVERSATION_ID,
                TENANT_ID,
                2,
                "Hello! How can I help you today?",
                Clock.systemDefaultZone()
        );

        assertThat(turn.getConversationId()).isEqualTo(CONVERSATION_ID);
        assertThat(turn.getTenantId()).isEqualTo(TENANT_ID);
        assertThat(turn.getSequenceNumber()).isEqualTo(2);
        assertThat(turn.getRole()).isEqualTo(TurnRole.ASSISTANT);
        assertThat(turn.getContent()).isEqualTo("Hello! How can I help you today?");
        assertThat(turn.getIntent()).isNull();
        assertThat(turn.getExtractedSlots()).isEmpty();
        assertThat(turn.getConfidence()).isNull();
        assertThat(turn.getTimestamp()).isNotNull();
        assertThat(turn.isUser()).isFalse();
        assertThat(turn.isAssistant()).isTrue();
    }

    @Test
    void shouldDetectExtractedSlots() {
        Turn withSlots = Turn.user(
                CONVERSATION_ID,
                TENANT_ID,
                1,
                "Book for tomorrow",
                Intent.of(IntentType.BOOK_APPOINTMENT),
                Map.of("preferred_date", "2026-02-03"),
                Confidence.medium(),
                Clock.systemDefaultZone()
        );

        Turn withoutSlots = Turn.assistant(
                CONVERSATION_ID,
                TENANT_ID,
                2,
                "OK",
                Clock.systemDefaultZone()
        );

        assertThat(withSlots.hasExtractedSlots()).isTrue();
        assertThat(withoutSlots.hasExtractedSlots()).isFalse();
    }

    @Test
    void shouldHaveReadableToString() {
        Turn turn = Turn.user(
                CONVERSATION_ID,
                TENANT_ID,
                1,
                "I want to book an appointment",
                Intent.of(IntentType.BOOK_APPOINTMENT),
                Map.of(),
                Confidence.high(),
                Clock.systemDefaultZone()
        );

        String str = turn.toString();
        assertThat(str).contains("seq=1");
        assertThat(str).contains("role=USER");
        assertThat(str).contains("BOOK_APPOINTMENT");
    }
}
