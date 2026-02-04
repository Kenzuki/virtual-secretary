package com.worksphere.secretary.conversation.domain.action;

/**
 * Strategy interface for executable actions in the conversation flow.
 * <p>
 * This interface follows the Strategy pattern, allowing different action implementations
 * to be executed based on the LLM's decisions and conversation state.
 * <p>
 * Actions represent business operations that can be performed during a conversation, such as:
 * - Checking availability
 * - Creating bookings
 * - Looking up FAQ information
 * - Transferring to human agents
 * <p>
 * Each action implementation is registered in the ActionExecutor and can be
 * invoked by name.
 *
 * @param <T> the type of data returned by this action
 */
public interface Action<T> {

    /**
     * Gets the unique name/identifier for this action.
     * <p>
     * This name is used to register and retrieve the action from the ActionExecutor.
     * By convention, use UPPER_SNAKE_CASE matching the ConversationAction enum values.
     *
     * @return the action name (e.g., "CHECK_AVAILABILITY", "CREATE_BOOKING")
     */
    String getName();

    /**
     * Executes the action with the given context.
     * <p>
     * This method performs the actual business logic of the action,
     * using information from the context to complete the operation.
     * <p>
     * Implementations should:
     * - Extract necessary parameters from the context
     * - Perform validation
     * - Execute the business operation
     * - Return a result indicating success or failure
     *
     * @param context the action context containing conversation state and parameters
     * @return the result of the action execution
     */
    ActionResult<T> execute(ActionContext context);

    /**
     * Checks if this action can be executed with the given context.
     * <p>
     * This method validates that all required parameters are present
     * and that the action can be performed in the current state.
     * <p>
     * Default implementation returns true. Override to add validation logic.
     *
     * @param context the action context to validate
     * @return true if the action can be executed, false otherwise
     */
    default boolean canExecute(ActionContext context) {
        return true;
    }

    /**
     * Gets a human-readable description of this action.
     * <p>
     * Default implementation returns the action name.
     * Override to provide a more detailed description.
     *
     * @return a description of what this action does
     */
    default String getDescription() {
        return getName();
    }
}
