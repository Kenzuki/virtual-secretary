package com.worksphere.secretary.conversation.domain.service;

import com.worksphere.secretary.conversation.domain.model.ConversationContext;
import com.worksphere.secretary.conversation.domain.model.ConversationSlot;
import com.worksphere.secretary.conversation.domain.model.Intent;
import com.worksphere.secretary.conversation.domain.model.IntentType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DefaultSlotFillingEngineTest {

    private DefaultSlotFillingEngine engine;

    @BeforeEach
    void setUp() {
        engine = new DefaultSlotFillingEngine();
    }

    @Test
    @DisplayName("Should identify all missing slots for BOOK_APPOINTMENT intent with empty slots")
    void testIdentifyMissingSlots_BookingIntent_EmptySlots() {
        // Given
        Intent intent = Intent.of(IntentType.BOOK_APPOINTMENT);
        ConversationSlot emptySlots = ConversationSlot.empty();

        // When
        List<String> missingSlots = engine.identifyMissingSlots(intent, emptySlots);

        // Then
        assertThat(missingSlots)
            .hasSize(4)
            .contains(
                ConversationSlot.SERVICE_TYPE,
                ConversationSlot.DATETIME_ISO,
                ConversationSlot.CUSTOMER_NAME,
                ConversationSlot.CUSTOMER_PHONE
            );
    }

    @Test
    @DisplayName("Should identify partial missing slots for BOOK_APPOINTMENT intent")
    void testIdentifyMissingSlots_BookingIntent_PartialSlots() {
        // Given
        Intent intent = Intent.of(IntentType.BOOK_APPOINTMENT);
        ConversationSlot partialSlots = ConversationSlot.of(Map.of(
            ConversationSlot.SERVICE_TYPE, "haircut",
            ConversationSlot.CUSTOMER_NAME, "John Smith"
        ));

        // When
        List<String> missingSlots = engine.identifyMissingSlots(intent, partialSlots);

        // Then
        assertThat(missingSlots)
            .hasSize(2)
            .contains(
                ConversationSlot.DATETIME_ISO,
                ConversationSlot.CUSTOMER_PHONE
            )
            .doesNotContain(
                ConversationSlot.SERVICE_TYPE,
                ConversationSlot.CUSTOMER_NAME
            );
    }

    @Test
    @DisplayName("Should identify missing slots for RESCHEDULE intent")
    void testIdentifyMissingSlots_RescheduleIntent() {
        // Given
        Intent intent = Intent.of(IntentType.RESCHEDULE);
        ConversationSlot emptySlots = ConversationSlot.empty();

        // When
        List<String> missingSlots = engine.identifyMissingSlots(intent, emptySlots);

        // Then
        assertThat(missingSlots)
            .hasSize(2)
            .contains(
                ConversationSlot.DATETIME_ISO,
                ConversationSlot.CUSTOMER_PHONE
            );
    }

    @Test
    @DisplayName("Should identify missing slots for CANCEL intent")
    void testIdentifyMissingSlots_CancelIntent() {
        // Given
        Intent intent = Intent.of(IntentType.CANCEL);
        ConversationSlot emptySlots = ConversationSlot.empty();

        // When
        List<String> missingSlots = engine.identifyMissingSlots(intent, emptySlots);

        // Then
        assertThat(missingSlots)
            .hasSize(1)
            .contains(ConversationSlot.CUSTOMER_PHONE);
    }

    @Test
    @DisplayName("Should calculate 0% completion for empty slots")
    void testCalculateCompletionPercentage_Empty() {
        // Given
        Intent intent = Intent.of(IntentType.BOOK_APPOINTMENT);
        ConversationSlot emptySlots = ConversationSlot.empty();

        // When
        double completion = engine.calculateCompletionPercentage(intent, emptySlots);

        // Then
        assertThat(completion).isEqualTo(0.0);
    }

    @Test
    @DisplayName("Should calculate 50% completion for half-filled slots")
    void testCalculateCompletionPercentage_Partial() {
        // Given
        Intent intent = Intent.of(IntentType.BOOK_APPOINTMENT);
        ConversationSlot partialSlots = ConversationSlot.of(Map.of(
            ConversationSlot.SERVICE_TYPE, "haircut",
            ConversationSlot.DATETIME_ISO, "2026-02-04T14:00:00"
        ));

        // When
        double completion = engine.calculateCompletionPercentage(intent, partialSlots);

        // Then
        assertThat(completion).isEqualTo(0.5); // 2 out of 4 slots
    }

    @Test
    @DisplayName("Should calculate 100% completion for all filled slots")
    void testCalculateCompletionPercentage_Complete() {
        // Given
        Intent intent = Intent.of(IntentType.BOOK_APPOINTMENT);
        ConversationSlot completeSlots = ConversationSlot.of(Map.of(
            ConversationSlot.SERVICE_TYPE, "haircut",
            ConversationSlot.DATETIME_ISO, "2026-02-04T14:00:00",
            ConversationSlot.CUSTOMER_NAME, "John Smith",
            ConversationSlot.CUSTOMER_PHONE, "555-1234"
        ));

        // When
        double completion = engine.calculateCompletionPercentage(intent, completeSlots);

        // Then
        assertThat(completion).isEqualTo(1.0);
    }

    @Test
    @DisplayName("Should prioritize SERVICE_TYPE when determining next slot")
    void testDetermineNextSlotToRequest_PrioritizesServiceType() {
        // Given
        List<String> missingSlots = List.of(
            ConversationSlot.CUSTOMER_PHONE,
            ConversationSlot.SERVICE_TYPE,
            ConversationSlot.DATETIME_ISO
        );
        ConversationContext context = ConversationContext.of(List.of(), ConversationSlot.empty(), null);

        // When
        String nextSlot = engine.determineNextSlotToRequest(missingSlots, context);

        // Then
        assertThat(nextSlot).isEqualTo(ConversationSlot.SERVICE_TYPE); // Highest priority
    }

    @Test
    @DisplayName("Should prioritize DATETIME_ISO when SERVICE_TYPE is filled")
    void testDetermineNextSlotToRequest_PrioritizesDateTime() {
        // Given
        List<String> missingSlots = List.of(
            ConversationSlot.CUSTOMER_PHONE,
            ConversationSlot.CUSTOMER_NAME,
            ConversationSlot.DATETIME_ISO
        );
        ConversationContext context = ConversationContext.of(List.of(), ConversationSlot.empty(), null);

        // When
        String nextSlot = engine.determineNextSlotToRequest(missingSlots, context);

        // Then
        assertThat(nextSlot).isEqualTo(ConversationSlot.DATETIME_ISO); // Second highest priority
    }

    @Test
    @DisplayName("Should return true when all required slots are filled")
    void testIsSlotFillingComplete_True() {
        // Given
        Intent intent = Intent.of(IntentType.BOOK_APPOINTMENT);
        ConversationSlot completeSlots = ConversationSlot.of(Map.of(
            ConversationSlot.SERVICE_TYPE, "haircut",
            ConversationSlot.DATETIME_ISO, "2026-02-04T14:00:00",
            ConversationSlot.CUSTOMER_NAME, "John Smith",
            ConversationSlot.CUSTOMER_PHONE, "555-1234"
        ));

        // When
        boolean isComplete = engine.isSlotFillingComplete(intent, completeSlots);

        // Then
        assertThat(isComplete).isTrue();
    }

    @Test
    @DisplayName("Should return false when slots are incomplete")
    void testIsSlotFillingComplete_False() {
        // Given
        Intent intent = Intent.of(IntentType.BOOK_APPOINTMENT);
        ConversationSlot partialSlots = ConversationSlot.of(Map.of(
            ConversationSlot.SERVICE_TYPE, "haircut"
        ));

        // When
        boolean isComplete = engine.isSlotFillingComplete(intent, partialSlots);

        // Then
        assertThat(isComplete).isFalse();
    }

    @Test
    @DisplayName("Should handle null intent gracefully")
    void testIdentifyMissingSlots_NullIntent() {
        // Given
        ConversationSlot slots = ConversationSlot.empty();

        // When
        List<String> missingSlots = engine.identifyMissingSlots(null, slots);

        // Then
        assertThat(missingSlots).isEmpty();
    }

    @Test
    @DisplayName("Should handle null slots gracefully")
    void testIdentifyMissingSlots_NullSlots() {
        // Given
        Intent intent = Intent.of(IntentType.BOOK_APPOINTMENT);

        // When
        List<String> missingSlots = engine.identifyMissingSlots(intent, null);

        // Then
        assertThat(missingSlots).isEmpty();
    }
}
