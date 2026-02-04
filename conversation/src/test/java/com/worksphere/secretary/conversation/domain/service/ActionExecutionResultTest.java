package com.worksphere.secretary.conversation.domain.service;

import com.worksphere.secretary.conversation.domain.action.ActionResult;
import com.worksphere.secretary.conversation.domain.model.ConversationAction;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for ActionExecutionResult.
 */
class ActionExecutionResultTest {

    @Test
    void shouldCreateSkippedResult() {
        // When
        ActionExecutionResult result = ActionExecutionResult.skipped(ConversationAction.CONTINUE_SLOT_FILLING);

        // Then
        assertEquals(ConversationAction.CONTINUE_SLOT_FILLING, result.conversationAction());
        assertNull(result.actionName());
        assertFalse(result.wasExecuted());
        assertFalse(result.wasSuccessful());
        assertFalse(result.hasFailed());
        assertNull(result.errorMessage());
        assertNull(result.actionResult());
    }

    @Test
    void shouldCreateSuccessResult() {
        // Given
        ActionResult<?> actionResult = ActionResult.success("test-data", Map.of("key", "value"));

        // When
        ActionExecutionResult result = ActionExecutionResult.success(
            ConversationAction.EXECUTE_BOOKING,
            "CREATE_BOOKING",
            actionResult
        );

        // Then
        assertEquals(ConversationAction.EXECUTE_BOOKING, result.conversationAction());
        assertEquals("CREATE_BOOKING", result.actionName());
        assertTrue(result.wasExecuted());
        assertTrue(result.wasSuccessful());
        assertFalse(result.hasFailed());
        assertNull(result.errorMessage());
        assertNotNull(result.actionResult());
        assertEquals(actionResult, result.actionResult());
    }

    @Test
    void shouldCreateFailureResult() {
        // Given
        ActionResult<?> actionResult = ActionResult.failure("Calendar service unavailable");

        // When
        ActionExecutionResult result = ActionExecutionResult.failure(
            ConversationAction.EXECUTE_BOOKING,
            "CREATE_BOOKING",
            "Calendar service unavailable",
            actionResult
        );

        // Then
        assertEquals(ConversationAction.EXECUTE_BOOKING, result.conversationAction());
        assertEquals("CREATE_BOOKING", result.actionName());
        assertTrue(result.wasExecuted());
        assertFalse(result.wasSuccessful());
        assertTrue(result.hasFailed());
        assertEquals("Calendar service unavailable", result.errorMessage());
        assertNotNull(result.actionResult());
        assertEquals(actionResult, result.actionResult());
    }

    @Test
    void shouldProvideCorrectStatusMethods() {
        // Test skipped result
        ActionExecutionResult skipped = ActionExecutionResult.skipped(ConversationAction.WAIT);
        assertFalse(skipped.wasExecuted());
        assertFalse(skipped.wasSuccessful());
        assertFalse(skipped.hasFailed());

        // Test successful result
        ActionExecutionResult success = ActionExecutionResult.success(
            ConversationAction.EXECUTE_BOOKING,
            "CREATE_BOOKING",
            ActionResult.success("data")
        );
        assertTrue(success.wasExecuted());
        assertTrue(success.wasSuccessful());
        assertFalse(success.hasFailed());

        // Test failed result
        ActionExecutionResult failure = ActionExecutionResult.failure(
            ConversationAction.EXECUTE_BOOKING,
            "CREATE_BOOKING",
            "Error",
            ActionResult.failure("Error")
        );
        assertTrue(failure.wasExecuted());
        assertFalse(failure.wasSuccessful());
        assertTrue(failure.hasFailed());
    }
}
