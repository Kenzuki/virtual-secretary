package com.worksphere.secretary.conversation.domain.service;

import com.worksphere.secretary.conversation.domain.action.ActionContext;
import com.worksphere.secretary.conversation.domain.action.ActionExecutor;
import com.worksphere.secretary.conversation.domain.action.ActionResult;
import com.worksphere.secretary.conversation.domain.model.*;
import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for ActionOrchestrationService.
 */
@ExtendWith(MockitoExtension.class)
class ActionOrchestrationServiceTest {

    @Mock
    private ActionExecutor actionExecutor;

    private ActionOrchestrationService service;
    private TenantId tenantId;
    private Conversation conversation;

    @BeforeEach
    void setUp() {
        service = new ActionOrchestrationService(actionExecutor);
        tenantId = TenantId.of(UUID.randomUUID());

        // Create a test conversation
        conversation = Conversation.start(tenantId.value(), CallerId.of("+1234567890"));
        conversation.addUserTurn(
            "I want to book an appointment",
            Intent.of(IntentType.BOOK_APPOINTMENT, "Book appointment"),
            Map.of("service", "haircut", "date", "tomorrow"),
            Confidence.high()
        );
    }

    @Test
    void shouldIdentifyExecutableActions() {
        // Executable actions
        assertTrue(service.requiresActionExecution(ConversationAction.EXECUTE_BOOKING));
        assertTrue(service.requiresActionExecution(ConversationAction.EXECUTE_RESCHEDULE));
        assertTrue(service.requiresActionExecution(ConversationAction.EXECUTE_CANCEL));
        assertTrue(service.requiresActionExecution(ConversationAction.PROVIDE_INFORMATION));
        assertTrue(service.requiresActionExecution(ConversationAction.ESCALATE));

        // Non-executable actions
        assertFalse(service.requiresActionExecution(ConversationAction.CONTINUE_SLOT_FILLING));
        assertFalse(service.requiresActionExecution(ConversationAction.REQUEST_CLARIFICATION));
        assertFalse(service.requiresActionExecution(ConversationAction.PROCEED_TO_CONFIRMATION));
        assertFalse(service.requiresActionExecution(ConversationAction.END_CONVERSATION));
        assertFalse(service.requiresActionExecution(ConversationAction.WAIT));

        // Null
        assertFalse(service.requiresActionExecution(null));
    }

    @Test
    void shouldSkipNonExecutableActions() {
        // When
        Result<ActionExecutionResult> result = service.executeActionIfNeeded(
            ConversationAction.CONTINUE_SLOT_FILLING,
            conversation,
            tenantId
        );

        // Then
        assertTrue(result.isSuccess());
        ActionExecutionResult execResult = result.getValue().orElseThrow();
        assertFalse(execResult.wasExecuted());
        assertEquals(ConversationAction.CONTINUE_SLOT_FILLING, execResult.conversationAction());

        // Verify no action execution
        verifyNoInteractions(actionExecutor);
    }

    @Test
    void shouldExecuteBookingActionSuccessfully() {
        // Given
        Map<String, Object> metadata = Map.of(
            "appointmentId", UUID.randomUUID(),
            "scheduledAt", "2025-01-15T10:00:00"
        );
        ActionResult<Object> actionResult = ActionResult.success("Booking created", metadata);
        when(actionExecutor.execute(eq("CREATE_BOOKING"), any(ActionContext.class)))
            .thenReturn(actionResult);

        // When
        Result<ActionExecutionResult> result = service.executeActionIfNeeded(
            ConversationAction.EXECUTE_BOOKING,
            conversation,
            tenantId
        );

        // Then
        assertTrue(result.isSuccess());
        ActionExecutionResult execResult = result.getValue().orElseThrow();
        assertTrue(execResult.wasExecuted());
        assertTrue(execResult.wasSuccessful());
        assertFalse(execResult.hasFailed());
        assertEquals("CREATE_BOOKING", execResult.actionName());
        assertEquals(ConversationAction.EXECUTE_BOOKING, execResult.conversationAction());
        assertNotNull(execResult.actionResult());

        // Verify action was executed with correct context
        ArgumentCaptor<ActionContext> contextCaptor = ArgumentCaptor.forClass(ActionContext.class);
        verify(actionExecutor).execute(eq("CREATE_BOOKING"), contextCaptor.capture());

        ActionContext capturedContext = contextCaptor.getValue();
        assertEquals(tenantId, capturedContext.tenantId());
        assertEquals(conversation, capturedContext.conversation());
    }

    @Test
    void shouldHandleActionExecutionFailure() {
        // Given
        ActionResult<Object> actionResult = ActionResult.failure("Calendar service unavailable");
        when(actionExecutor.execute(eq("CREATE_BOOKING"), any(ActionContext.class)))
            .thenReturn(actionResult);

        // When
        Result<ActionExecutionResult> result = service.executeActionIfNeeded(
            ConversationAction.EXECUTE_BOOKING,
            conversation,
            tenantId
        );

        // Then
        assertTrue(result.isSuccess());
        ActionExecutionResult execResult = result.getValue().orElseThrow();
        assertTrue(execResult.wasExecuted());
        assertFalse(execResult.wasSuccessful());
        assertTrue(execResult.hasFailed());
        assertEquals("Calendar service unavailable", execResult.errorMessage());
    }

    @Test
    void shouldHandleActionExecutionException() {
        // Given
        when(actionExecutor.execute(eq("CREATE_BOOKING"), any(ActionContext.class)))
            .thenThrow(new RuntimeException("Unexpected error"));

        // When
        Result<ActionExecutionResult> result = service.executeActionIfNeeded(
            ConversationAction.EXECUTE_BOOKING,
            conversation,
            tenantId
        );

        // Then
        assertTrue(result.isFailure());
        assertTrue(result.getError().orElseThrow().contains("Unexpected error"));
    }

    @Test
    void shouldFailWhenNoIntentAvailable() {
        // Given - create conversation without intent
        Conversation conversationWithoutIntent = Conversation.start(
            tenantId.value(),
            CallerId.of("+1234567890")
        );

        // When
        Result<ActionExecutionResult> result = service.executeActionIfNeeded(
            ConversationAction.EXECUTE_BOOKING,
            conversationWithoutIntent,
            tenantId
        );

        // Then
        assertTrue(result.isFailure());
        assertTrue(result.getError().orElseThrow().contains("No intent available"));

        // Verify no action execution
        verifyNoInteractions(actionExecutor);
    }

    @Test
    void shouldMapConversationActionsToActionNames() {
        // Test mapping for EXECUTE_BOOKING
        when(actionExecutor.execute(eq("CREATE_BOOKING"), any(ActionContext.class)))
            .thenReturn(ActionResult.success("ok"));
        service.executeActionIfNeeded(ConversationAction.EXECUTE_BOOKING, conversation, tenantId);
        verify(actionExecutor).execute(eq("CREATE_BOOKING"), any(ActionContext.class));

        // Test mapping for PROVIDE_INFORMATION
        reset(actionExecutor);
        when(actionExecutor.execute(eq("LOOKUP_FAQ"), any(ActionContext.class)))
            .thenReturn(ActionResult.success("ok"));
        service.executeActionIfNeeded(ConversationAction.PROVIDE_INFORMATION, conversation, tenantId);
        verify(actionExecutor).execute(eq("LOOKUP_FAQ"), any(ActionContext.class));

        // Test mapping for ESCALATE
        reset(actionExecutor);
        when(actionExecutor.execute(eq("TRANSFER_HUMAN"), any(ActionContext.class)))
            .thenReturn(ActionResult.success("ok"));
        service.executeActionIfNeeded(ConversationAction.ESCALATE, conversation, tenantId);
        verify(actionExecutor).execute(eq("TRANSFER_HUMAN"), any(ActionContext.class));
    }

    @Test
    void shouldBuildCorrectActionContext() {
        // Given
        Map<String, String> slots = new HashMap<>();
        slots.put("service", "haircut");
        slots.put("date", "tomorrow");

        Intent intent = Intent.of(IntentType.BOOK_APPOINTMENT, "Book appointment");
        conversation.addUserTurn("Book for tomorrow", intent, slots, Confidence.high());

        when(actionExecutor.execute(eq("CREATE_BOOKING"), any(ActionContext.class)))
            .thenReturn(ActionResult.success("ok"));

        // When
        service.executeActionIfNeeded(ConversationAction.EXECUTE_BOOKING, conversation, tenantId);

        // Then
        ArgumentCaptor<ActionContext> contextCaptor = ArgumentCaptor.forClass(ActionContext.class);
        verify(actionExecutor).execute(eq("CREATE_BOOKING"), contextCaptor.capture());

        ActionContext context = contextCaptor.getValue();
        assertEquals(tenantId, context.tenantId());
        assertEquals(conversation, context.conversation());
        assertEquals(intent, context.intent());
        assertNotNull(context.slots());
        assertTrue(context.hasSlot("service"));
        assertTrue(context.hasSlot("date"));
    }

    @Test
    void shouldThrowWhenActionHasNoMapping() throws Exception {
        // CONTINUE_SLOT_FILLING is a valid enum value but has no name mapping and does not
        // pass requiresActionExecution(), so it can only reach mapConversationActionToActionName
        // if the guard in executeActionIfNeeded is bypassed.  We test the method directly via
        // reflection to ensure the default branch throws rather than returning null.
        Method method = ActionOrchestrationService.class
            .getDeclaredMethod("mapConversationActionToActionName", ConversationAction.class);
        method.setAccessible(true);

        InvocationTargetException ex = assertThrows(InvocationTargetException.class,
            () -> method.invoke(service, ConversationAction.CONTINUE_SLOT_FILLING));

        assertInstanceOf(IllegalStateException.class, ex.getCause());
        assertTrue(ex.getCause().getMessage().contains("CONTINUE_SLOT_FILLING"));
    }

    @Test
    void shouldRejectNullParameters() {
        assertThrows(NullPointerException.class, () ->
            new ActionOrchestrationService(null)
        );

        assertThrows(NullPointerException.class, () ->
            service.executeActionIfNeeded(null, conversation, tenantId)
        );

        assertThrows(NullPointerException.class, () ->
            service.executeActionIfNeeded(ConversationAction.EXECUTE_BOOKING, null, tenantId)
        );

        assertThrows(NullPointerException.class, () ->
            service.executeActionIfNeeded(ConversationAction.EXECUTE_BOOKING, conversation, null)
        );
    }
}
