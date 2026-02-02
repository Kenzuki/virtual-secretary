package com.worksphere.secretary.conversation.domain.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IntentTest {

    @Test
    void shouldCreateIntentWithTypeAndDescription() {
        Intent intent = Intent.of(IntentType.BOOK_APPOINTMENT, "User wants to book a haircut");

        assertThat(intent.getType()).isEqualTo(IntentType.BOOK_APPOINTMENT);
        assertThat(intent.getDescription()).isEqualTo("User wants to book a haircut");
    }

    @Test
    void shouldCreateIntentWithTypeOnly() {
        Intent intent = Intent.of(IntentType.GREETING);

        assertThat(intent.getType()).isEqualTo(IntentType.GREETING);
        assertThat(intent.getDescription()).isNull();
    }

    @Test
    void shouldCreateUnknownIntent() {
        Intent intent = Intent.unknown();

        assertThat(intent.getType()).isEqualTo(IntentType.UNKNOWN);
        assertThat(intent.getDescription()).isNull();
    }

    @Test
    void shouldThrowExceptionWhenTypeIsNull() {
        assertThatThrownBy(() -> Intent.of(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("Intent type cannot be null");
    }

    @Test
    void shouldIdentifyBookingRelatedIntents() {
        assertThat(Intent.of(IntentType.BOOK_APPOINTMENT).isBookingRelated()).isTrue();
        assertThat(Intent.of(IntentType.RESCHEDULE).isBookingRelated()).isTrue();
        assertThat(Intent.of(IntentType.CANCEL).isBookingRelated()).isTrue();

        assertThat(Intent.of(IntentType.GREETING).isBookingRelated()).isFalse();
        assertThat(Intent.of(IntentType.INFO_QUERY).isBookingRelated()).isFalse();
    }

    @Test
    void shouldIdentifyIntentsRequiringSlotFilling() {
        assertThat(Intent.of(IntentType.BOOK_APPOINTMENT).requiresSlotFilling()).isTrue();
        assertThat(Intent.of(IntentType.RESCHEDULE).requiresSlotFilling()).isTrue();
        assertThat(Intent.of(IntentType.CANCEL).requiresSlotFilling()).isTrue();

        assertThat(Intent.of(IntentType.GREETING).requiresSlotFilling()).isFalse();
    }

    @Test
    void shouldIdentifyIntentsThatShouldEndConversation() {
        assertThat(Intent.of(IntentType.GOODBYE).shouldEndConversation()).isTrue();
        assertThat(Intent.of(IntentType.ESCALATE).shouldEndConversation()).isTrue();

        assertThat(Intent.of(IntentType.GREETING).shouldEndConversation()).isFalse();
        assertThat(Intent.of(IntentType.BOOK_APPOINTMENT).shouldEndConversation()).isFalse();
    }

    @Test
    void shouldImplementEqualsAndHashCode() {
        Intent intent1 = Intent.of(IntentType.BOOK_APPOINTMENT, "Booking");
        Intent intent2 = Intent.of(IntentType.BOOK_APPOINTMENT, "Booking");
        Intent intent3 = Intent.of(IntentType.BOOK_APPOINTMENT, "Different description");
        Intent intent4 = Intent.of(IntentType.CANCEL);

        assertThat(intent1).isEqualTo(intent2);
        assertThat(intent1.hashCode()).isEqualTo(intent2.hashCode());

        assertThat(intent1).isNotEqualTo(intent3);
        assertThat(intent1).isNotEqualTo(intent4);
    }

    @Test
    void shouldHaveReadableToString() {
        Intent withDescription = Intent.of(IntentType.BOOK_APPOINTMENT, "User wants haircut");
        Intent withoutDescription = Intent.of(IntentType.GREETING);

        assertThat(withDescription.toString())
                .contains("BOOK_APPOINTMENT")
                .contains("User wants haircut");

        assertThat(withoutDescription.toString())
                .contains("GREETING");
    }
}
