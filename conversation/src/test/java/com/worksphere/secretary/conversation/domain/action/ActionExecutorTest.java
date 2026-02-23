package com.worksphere.secretary.conversation.domain.action;

import com.worksphere.secretary.conversation.domain.model.*;
import com.worksphere.secretary.domain.common.TenantId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Timeout;

import static org.assertj.core.api.Assertions.*;

class ActionExecutorTest {

    private ActionExecutor executor;
    private TestAction testAction;
    private ActionContext testContext;

    @BeforeEach
    void setUp() {
        executor = new ActionExecutor();
        testAction = new TestAction();

        // Create test context
        TenantId tenantId = new TenantId(UUID.randomUUID());
        Conversation conversation = Conversation.start(tenantId.value(), CallerId.of("+1234567890"));
        Intent intent = Intent.of(IntentType.INFO_QUERY);
        ConversationSlot slots = ConversationSlot.empty();

        testContext = new ActionContext(tenantId, conversation, intent, slots);
    }

    @Test
    void shouldRegisterAction() {
        // When
        executor.registerAction(testAction);

        // Then
        assertThat(executor.hasAction("TEST_ACTION")).isTrue();
        assertThat(executor.getActionCount()).isEqualTo(1);
    }

    @Test
    void shouldUnregisterAction() {
        // Given
        executor.registerAction(testAction);

        // When
        boolean removed = executor.unregisterAction("TEST_ACTION");

        // Then
        assertThat(removed).isTrue();
        assertThat(executor.hasAction("TEST_ACTION")).isFalse();
        assertThat(executor.getActionCount()).isEqualTo(0);
    }

    @Test
    void shouldReturnFalseWhenUnregisteringNonExistentAction() {
        // When
        boolean removed = executor.unregisterAction("NON_EXISTENT");

        // Then
        assertThat(removed).isFalse();
    }

    @Test
    void shouldGetRegisteredAction() {
        // Given
        executor.registerAction(testAction);

        // When
        Optional<Action<?>> action = executor.getAction("TEST_ACTION");

        // Then
        assertThat(action).isPresent();
        assertThat(action.get()).isEqualTo(testAction);
    }

    @Test
    void shouldReturnEmptyWhenGettingNonExistentAction() {
        // When
        Optional<Action<?>> action = executor.getAction("NON_EXISTENT");

        // Then
        assertThat(action).isEmpty();
    }

    @Test
    void shouldExecuteRegisteredAction() {
        // Given
        executor.registerAction(testAction);

        // When
        ActionResult<String> result = executor.execute("TEST_ACTION", testContext);

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getData()).contains("Test action executed");
    }

    @Test
    void shouldReturnFailureWhenExecutingNonExistentAction() {
        // When
        ActionResult<String> result = executor.execute("NON_EXISTENT", testContext);

        // Then
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getErrorMessage())
            .isPresent()
            .get()
            .asString()
            .contains("not found");
    }

    @Test
    void shouldReturnFailureWhenActionCannotExecute() {
        // Given
        TestAction nonExecutableAction = new TestAction(false);
        executor.registerAction(nonExecutableAction);

        // When
        ActionResult<String> result = executor.execute("TEST_ACTION", testContext);

        // Then
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getErrorMessage())
            .isPresent()
            .get()
            .asString()
            .contains("cannot be executed");
    }

    @Test
    void shouldHandleExceptionDuringExecution() {
        // Given
        FailingAction failingAction = new FailingAction();
        executor.registerAction(failingAction);

        // When
        ActionResult<String> result = executor.execute("FAILING_ACTION", testContext);

        // Then
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getErrorMessage())
            .isPresent()
            .get()
            .asString()
            .contains("execution failed");
    }

    @Test
    void shouldReplaceExistingAction() {
        // Given
        executor.registerAction(testAction);
        TestAction newAction = new TestAction();

        // When
        executor.registerAction(newAction);

        // Then
        assertThat(executor.getActionCount()).isEqualTo(1);
        Optional<Action<?>> action = executor.getAction("TEST_ACTION");
        assertThat(action).isPresent();
        assertThat(action.get()).isEqualTo(newAction);
    }

    @Test
    void shouldClearAllActions() {
        // Given
        executor.registerAction(testAction);
        executor.registerAction(new TestAction2());

        // When
        executor.clearAll();

        // Then
        assertThat(executor.getActionCount()).isEqualTo(0);
        assertThat(executor.getRegisteredActionNames()).isEmpty();
    }

    @Test
    void shouldGetAllRegisteredActionNames() {
        // Given
        executor.registerAction(testAction);
        executor.registerAction(new TestAction2());

        // When
        var names = executor.getRegisteredActionNames();

        // Then
        assertThat(names).containsExactlyInAnyOrder("TEST_ACTION", "TEST_ACTION_2");
    }

    @Test
    void shouldExecuteIfPresentForExistingAction() {
        // Given
        executor.registerAction(testAction);

        // When
        Optional<ActionResult<String>> result = executor.executeIfPresent("TEST_ACTION", testContext);

        // Then
        assertThat(result).isPresent();
        assertThat(result.get().isSuccess()).isTrue();
    }

    @Test
    void shouldReturnEmptyWhenExecuteIfPresentForNonExistentAction() {
        // When
        Optional<ActionResult<String>> result = executor.executeIfPresent("NON_EXISTENT", testContext);

        // Then
        assertThat(result).isEmpty();
    }

    // Test action implementations

    private static class TestAction implements Action<String> {
        private final boolean canExecute;

        TestAction() {
            this(true);
        }

        TestAction(boolean canExecute) {
            this.canExecute = canExecute;
        }

        @Override
        public String getName() {
            return "TEST_ACTION";
        }

        @Override
        public ActionResult<String> execute(ActionContext context) {
            return ActionResult.success("Test action executed");
        }

        @Override
        public boolean canExecute(ActionContext context) {
            return canExecute;
        }
    }

    private static class TestAction2 implements Action<String> {
        @Override
        public String getName() {
            return "TEST_ACTION_2";
        }

        @Override
        public ActionResult<String> execute(ActionContext context) {
            return ActionResult.success("Test action 2 executed");
        }
    }

    private static class FailingAction implements Action<String> {
        @Override
        public String getName() {
            return "FAILING_ACTION";
        }

        @Override
        public ActionResult<String> execute(ActionContext context) {
            throw new RuntimeException("Intentional failure for testing");
        }
    }

    private static class SlowAction implements Action<String> {
        private final long sleepMillis;

        SlowAction(long sleepMillis) {
            this.sleepMillis = sleepMillis;
        }

        @Override
        public String getName() {
            return "SLOW_ACTION";
        }

        @Override
        public ActionResult<String> execute(ActionContext context) {
            try {
                Thread.sleep(sleepMillis);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return ActionResult.success("Completed after delay");
        }
    }

    @Test
    @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void shouldReturnFailureWhenActionExceedsTimeout() {
        // Given - executor with 1s timeout; action sleeps 3s
        ActionExecutor timedExecutor = new ActionExecutor(List.of(), 1L);
        timedExecutor.registerAction(new SlowAction(3_000));

        // When
        long startMs = System.currentTimeMillis();
        ActionResult<String> result = timedExecutor.execute("SLOW_ACTION", testContext);
        long elapsedMs = System.currentTimeMillis() - startMs;

        // Then
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getErrorMessage())
            .isPresent()
            .get()
            .asString()
            .containsIgnoringCase("timed out")
            .contains("SLOW_ACTION")
            .contains("1s");
        assertThat(elapsedMs).isLessThan(2_500L);
    }
}
