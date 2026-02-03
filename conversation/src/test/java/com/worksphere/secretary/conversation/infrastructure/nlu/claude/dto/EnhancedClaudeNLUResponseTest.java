package com.worksphere.secretary.conversation.infrastructure.nlu.claude.dto;

import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class EnhancedClaudeNLUResponseTest {

    @Test
    void getSlots_shouldPreferNewSlotsField() {
        var response = new EnhancedClaudeNLUResponse(
            "GREETING",
            Map.of("name", "John"),          // new field
            Map.of("old_name", "Jane"),      // old field
            0.9,
            "Hello",
            "Old hello",
            "none",
            null
        );

        assertThat(response.getSlots())
            .containsEntry("name", "John")
            .doesNotContainKey("old_name");
    }

    @Test
    void getSlots_shouldFallbackToExtractedSlots() {
        var response = new EnhancedClaudeNLUResponse(
            "GREETING",
            null,                             // new field empty
            Map.of("name", "Jane"),           // old field
            0.9,
            null,
            null,
            null,
            null
        );

        assertThat(response.getSlots())
            .containsEntry("name", "Jane");
    }

    @Test
    void getSlots_shouldReturnEmptyMapWhenBothNull() {
        var response = new EnhancedClaudeNLUResponse(
            "GREETING",
            null,
            null,
            0.9,
            null,
            null,
            null,
            null
        );

        assertThat(response.getSlots())
            .isEmpty();
    }

    @Test
    void getSlots_shouldFallbackWhenNewFieldEmpty() {
        var response = new EnhancedClaudeNLUResponse(
            "GREETING",
            Collections.emptyMap(),           // new field empty
            Map.of("name", "Jane"),           // old field
            0.9,
            null,
            null,
            null,
            null
        );

        assertThat(response.getSlots())
            .containsEntry("name", "Jane");
    }

    @Test
    void getReplyText_shouldPreferNewReplyTextField() {
        var response = new EnhancedClaudeNLUResponse(
            "GREETING",
            null,
            null,
            0.9,
            "New reply",                      // new field
            "Old reply",                      // old field
            null,
            null
        );

        assertThat(response.getReplyText())
            .isEqualTo("New reply");
    }

    @Test
    void getReplyText_shouldFallbackToSuggestedResponse() {
        var response = new EnhancedClaudeNLUResponse(
            "GREETING",
            null,
            null,
            0.9,
            null,                             // new field empty
            "Old reply",                      // old field
            null,
            null
        );

        assertThat(response.getReplyText())
            .isEqualTo("Old reply");
    }

    @Test
    void getReplyText_shouldFallbackWhenNewFieldBlank() {
        var response = new EnhancedClaudeNLUResponse(
            "GREETING",
            null,
            null,
            0.9,
            "   ",                            // new field blank
            "Old reply",                      // old field
            null,
            null
        );

        assertThat(response.getReplyText())
            .isEqualTo("Old reply");
    }

    @Test
    void getReplyText_shouldReturnNullWhenBothNull() {
        var response = new EnhancedClaudeNLUResponse(
            "GREETING",
            null,
            null,
            0.9,
            null,
            null,
            null,
            null
        );

        assertThat(response.getReplyText())
            .isNull();
    }

    @Test
    void getActionOrDefault_shouldReturnActionWhenPresent() {
        var response = new EnhancedClaudeNLUResponse(
            "BOOK_APPOINTMENT",
            null,
            null,
            0.9,
            null,
            null,
            "create_booking",
            null
        );

        assertThat(response.getActionOrDefault())
            .isEqualTo("create_booking");
    }

    @Test
    void getActionOrDefault_shouldReturnNoneWhenNull() {
        var response = new EnhancedClaudeNLUResponse(
            "GREETING",
            null,
            null,
            0.9,
            null,
            null,
            null,
            null
        );

        assertThat(response.getActionOrDefault())
            .isEqualTo("none");
    }

    @Test
    void getActionOrDefault_shouldReturnNoneWhenBlank() {
        var response = new EnhancedClaudeNLUResponse(
            "GREETING",
            null,
            null,
            0.9,
            null,
            null,
            "   ",
            null
        );

        assertThat(response.getActionOrDefault())
            .isEqualTo("none");
    }

    @Test
    void getClarificationsOrEmpty_shouldReturnListWhenPresent() {
        var response = new EnhancedClaudeNLUResponse(
            "BOOK_APPOINTMENT",
            null,
            null,
            0.7,
            null,
            null,
            null,
            List.of("customer_name", "datetime")
        );

        assertThat(response.getClarificationsOrEmpty())
            .containsExactly("customer_name", "datetime");
    }

    @Test
    void getClarificationsOrEmpty_shouldReturnEmptyListWhenNull() {
        var response = new EnhancedClaudeNLUResponse(
            "GREETING",
            null,
            null,
            0.9,
            null,
            null,
            null,
            null
        );

        assertThat(response.getClarificationsOrEmpty())
            .isEmpty();
    }
}
