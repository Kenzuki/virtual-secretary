package com.worksphere.secretary.conversation.domain.action;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Registry and executor for conversation actions.
 * <p>
 * This class implements the Registry pattern, allowing actions to be registered
 * and executed by name. It provides:
 * - Registration of action implementations
 * - Lookup of actions by name
 * - Execution of actions with proper error handling
 * - Thread-safe operation
 * <p>
 * The ActionExecutor is the central component that orchestrates action execution
 * based on decisions made by the ConversationOrchestrator.
 */
public class ActionExecutor {
    private static final Logger logger = LoggerFactory.getLogger(ActionExecutor.class);
    private static final long DEFAULT_TIMEOUT_SECONDS = 30L;

    private final Map<String, Action<?>> actionRegistry;
    private final long timeoutSeconds;

    /**
     * Creates a new ActionExecutor with an empty registry and default timeout.
     */
    public ActionExecutor() {
        this(List.of(), DEFAULT_TIMEOUT_SECONDS);
    }

    /**
     * Creates a new ActionExecutor with pre-registered actions and default timeout.
     *
     * @param actions the actions to register
     */
    public ActionExecutor(List<Action<?>> actions) {
        this(actions, DEFAULT_TIMEOUT_SECONDS);
    }

    /**
     * Creates a new ActionExecutor with pre-registered actions and a custom timeout.
     *
     * @param actions        the actions to register
     * @param timeoutSeconds maximum seconds an action may run before being cancelled
     */
    public ActionExecutor(List<Action<?>> actions, long timeoutSeconds) {
        if (timeoutSeconds <= 0) {
            throw new IllegalArgumentException("timeoutSeconds must be positive, got: " + timeoutSeconds);
        }
        this.timeoutSeconds = timeoutSeconds;
        this.actionRegistry = new ConcurrentHashMap<>();
        if (actions != null) {
            actions.forEach(this::registerAction);
        }
    }

    /**
     * Registers an action in the executor.
     * <p>
     * If an action with the same name already exists, it will be replaced
     * and a warning will be logged.
     *
     * @param action the action to register
     * @throws NullPointerException if action is null
     */
    public void registerAction(Action<?> action) {
        Objects.requireNonNull(action, "Action cannot be null");
        Objects.requireNonNull(action.getName(), "Action name cannot be null");

        String actionName = action.getName();
        Action<?> existing = actionRegistry.put(actionName, action);

        if (existing != null) {
            logger.warn("Replaced existing action '{}' with new implementation: {}",
                actionName, action.getClass().getSimpleName());
        } else {
            logger.info("Registered action '{}': {}", actionName, action.getClass().getSimpleName());
        }
    }

    /**
     * Unregisters an action from the executor.
     *
     * @param actionName the name of the action to unregister
     * @return true if the action was removed, false if it didn't exist
     */
    public boolean unregisterAction(String actionName) {
        Action<?> removed = actionRegistry.remove(actionName);
        if (removed != null) {
            logger.info("Unregistered action '{}'", actionName);
            return true;
        }
        return false;
    }

    /**
     * Checks if an action with the given name is registered.
     *
     * @param actionName the action name to check
     * @return true if the action is registered, false otherwise
     */
    public boolean hasAction(String actionName) {
        return actionRegistry.containsKey(actionName);
    }

    /**
     * Gets an action by name.
     *
     * @param actionName the name of the action
     * @return Optional containing the action, or empty if not found
     */
    public Optional<Action<?>> getAction(String actionName) {
        return Optional.ofNullable(actionRegistry.get(actionName));
    }

    /**
     * Gets all registered action names.
     *
     * @return unmodifiable set of registered action names
     */
    public Set<String> getRegisteredActionNames() {
        return Collections.unmodifiableSet(actionRegistry.keySet());
    }

    /**
     * Executes an action by name with the given context.
     * <p>
     * This method:
     * 1. Looks up the action by name
     * 2. Validates that the action can be executed
     * 3. Executes the action
     * 4. Handles any errors
     *
     * @param actionName the name of the action to execute
     * @param context    the action context
     * @param <T>        the expected result type
     * @return the result of the action execution, or a failure result if action not found or cannot execute
     */
    @SuppressWarnings("unchecked")
    public <T> ActionResult<T> execute(String actionName, ActionContext context) {
        Objects.requireNonNull(actionName, "Action name cannot be null");
        Objects.requireNonNull(context, "ActionContext cannot be null");

        logger.debug("Attempting to execute action '{}' for tenant '{}'",
            actionName, context.tenantId());

        // Look up the action
        Action<?> action = actionRegistry.get(actionName);
        if (action == null) {
            logger.error("Action '{}' not found in registry", actionName);
            return ActionResult.failure("Action '" + actionName + "' not found");
        }

        // Validate that action can be executed
        if (!action.canExecute(context)) {
            logger.warn("Action '{}' cannot be executed with current context", actionName);
            return ActionResult.failure("Action '" + actionName + "' cannot be executed: preconditions not met");
        }

        // Execute the action with a timeout to prevent thread exhaustion
        try {
            logger.info("Executing action '{}' for tenant '{}' (timeout: {}s)",
                actionName, context.tenantId(), timeoutSeconds);

            ActionResult<?> result = CompletableFuture
                .supplyAsync(() -> action.execute(context))
                .orTimeout(timeoutSeconds, TimeUnit.SECONDS)
                .join();

            if (result.isSuccess()) {
                logger.info("Action '{}' completed successfully", actionName);
            } else {
                logger.warn("Action '{}' failed: {}", actionName, result.getErrorMessage().orElse("unknown error"));
            }

            return (ActionResult<T>) result;

        } catch (CompletionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof TimeoutException) {
                logger.error("Action '{}' timed out after {}s — external service did not respond",
                    actionName, timeoutSeconds);
                return ActionResult.failure(
                    "Action '" + actionName + "' timed out after " + timeoutSeconds + "s");
            }
            logger.error("Exception during execution of action '{}': {}", actionName, cause.getMessage(), cause);
            return ActionResult.failure("Action execution failed: " + cause.getMessage());
        }
    }

    /**
     * Executes an action if it exists, otherwise returns an empty Optional.
     * <p>
     * This is a safer alternative to execute() when you're not sure if the action exists.
     *
     * @param actionName the name of the action to execute
     * @param context    the action context
     * @param <T>        the expected result type
     * @return Optional containing the result, or empty if action doesn't exist
     */
    public <T> Optional<ActionResult<T>> executeIfPresent(String actionName, ActionContext context) {
        if (!hasAction(actionName)) {
            return Optional.empty();
        }
        return Optional.of(execute(actionName, context));
    }

    /**
     * Clears all registered actions.
     * <p>
     * This method should be used with caution, typically only in testing scenarios.
     */
    public void clearAll() {
        logger.warn("Clearing all registered actions");
        actionRegistry.clear();
    }

    /**
     * Gets the count of registered actions.
     *
     * @return the number of registered actions
     */
    public int getActionCount() {
        return actionRegistry.size();
    }
}
