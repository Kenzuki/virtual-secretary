package com.worksphere.secretary.conversation.domain.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class SuggestedActionTest {

    @Test
    void fromString_shouldHandleUppercaseWithUnderscores() {
        assertThat(SuggestedAction.fromString("CREATE_BOOKING"))
            .isEqualTo(SuggestedAction.CREATE_BOOKING);
        assertThat(SuggestedAction.fromString("TRANSFER_HUMAN"))
            .isEqualTo(SuggestedAction.TRANSFER_HUMAN);
    }

    @Test
    void fromString_shouldHandleLowercaseWithHyphens() {
        assertThat(SuggestedAction.fromString("create-booking"))
            .isEqualTo(SuggestedAction.CREATE_BOOKING);
        assertThat(SuggestedAction.fromString("transfer-human"))
            .isEqualTo(SuggestedAction.TRANSFER_HUMAN);
        assertThat(SuggestedAction.fromString("check-availability"))
            .isEqualTo(SuggestedAction.CHECK_AVAILABILITY);
    }

    @Test
    void fromString_shouldHandleLowercaseWithUnderscores() {
        assertThat(SuggestedAction.fromString("create_booking"))
            .isEqualTo(SuggestedAction.CREATE_BOOKING);
        assertThat(SuggestedAction.fromString("lookup_faq"))
            .isEqualTo(SuggestedAction.LOOKUP_FAQ);
    }

    @Test
    void fromString_shouldHandleMixedCase() {
        assertThat(SuggestedAction.fromString("Create-Booking"))
            .isEqualTo(SuggestedAction.CREATE_BOOKING);
        assertThat(SuggestedAction.fromString("Transfer_Human"))
            .isEqualTo(SuggestedAction.TRANSFER_HUMAN);
    }

    @Test
    void fromString_shouldHandleSingleWords() {
        assertThat(SuggestedAction.fromString("none"))
            .isEqualTo(SuggestedAction.NONE);
        assertThat(SuggestedAction.fromString("NONE"))
            .isEqualTo(SuggestedAction.NONE);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "invalid-action", "unknown", "something_else"})
    void fromString_shouldReturnNoneForInvalidValues(String input) {
        assertThat(SuggestedAction.fromString(input))
            .isEqualTo(SuggestedAction.NONE);
    }

    @Test
    void fromString_shouldReturnNoneForNull() {
        assertThat(SuggestedAction.fromString(null))
            .isEqualTo(SuggestedAction.NONE);
    }

    @Test
    void fromString_shouldHandleAllEnumValues() {
        assertThat(SuggestedAction.fromString("none"))
            .isEqualTo(SuggestedAction.NONE);
        assertThat(SuggestedAction.fromString("check-availability"))
            .isEqualTo(SuggestedAction.CHECK_AVAILABILITY);
        assertThat(SuggestedAction.fromString("create-booking"))
            .isEqualTo(SuggestedAction.CREATE_BOOKING);
        assertThat(SuggestedAction.fromString("update-booking"))
            .isEqualTo(SuggestedAction.UPDATE_BOOKING);
        assertThat(SuggestedAction.fromString("cancel-booking"))
            .isEqualTo(SuggestedAction.CANCEL_BOOKING);
        assertThat(SuggestedAction.fromString("lookup-faq"))
            .isEqualTo(SuggestedAction.LOOKUP_FAQ);
        assertThat(SuggestedAction.fromString("transfer-human"))
            .isEqualTo(SuggestedAction.TRANSFER_HUMAN);
    }

    @Test
    void fromString_shouldHandleWhitespace() {
        assertThat(SuggestedAction.fromString("  create-booking  "))
            .isEqualTo(SuggestedAction.CREATE_BOOKING);
    }
}
