package com.worksphere.secretary.conversation.domain.action;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Result of action execution with success/failure status and optional data.
 * <p>
 * This class wraps the result of executing an action, providing:
 * - Success/failure status
 * - Optional result data (generic type T)
 * - Optional error message
 * - Optional metadata (for additional context)
 * <p>
 * Actions return this type to communicate execution results back to the orchestrator.
 *
 * @param <T> the type of the result data
 */
public final class ActionResult<T> {
    private final boolean success;
    private final T data;
    private final String errorMessage;
    private final Map<String, Object> metadata;

    private ActionResult(boolean success, T data, String errorMessage, Map<String, Object> metadata) {
        this.success = success;
        this.data = data;
        this.errorMessage = errorMessage;
        this.metadata = metadata != null ? new HashMap<>(metadata) : new HashMap<>();
    }

    /**
     * Creates a successful action result with data.
     *
     * @param data the result data
     * @param <T>  the type of the result data
     * @return a successful ActionResult
     */
    public static <T> ActionResult<T> success(T data) {
        return new ActionResult<>(true, data, null, null);
    }

    /**
     * Creates a successful action result with data and metadata.
     *
     * @param data     the result data
     * @param metadata additional metadata
     * @param <T>      the type of the result data
     * @return a successful ActionResult with metadata
     */
    public static <T> ActionResult<T> success(T data, Map<String, Object> metadata) {
        return new ActionResult<>(true, data, null, metadata);
    }

    /**
     * Creates a successful action result without data.
     *
     * @param <T> the type of the result data
     * @return a successful ActionResult
     */
    public static <T> ActionResult<T> success() {
        return new ActionResult<>(true, null, null, null);
    }

    /**
     * Creates a failed action result with an error message.
     *
     * @param errorMessage the error message describing the failure
     * @param <T>          the type of the result data
     * @return a failed ActionResult
     */
    public static <T> ActionResult<T> failure(String errorMessage) {
        Objects.requireNonNull(errorMessage, "Error message cannot be null for failure result");
        return new ActionResult<>(false, null, errorMessage, null);
    }

    /**
     * Creates a failed action result with an error message and metadata.
     *
     * @param errorMessage the error message describing the failure
     * @param metadata     additional metadata about the failure
     * @param <T>          the type of the result data
     * @return a failed ActionResult with metadata
     */
    public static <T> ActionResult<T> failure(String errorMessage, Map<String, Object> metadata) {
        Objects.requireNonNull(errorMessage, "Error message cannot be null for failure result");
        return new ActionResult<>(false, null, errorMessage, metadata);
    }

    /**
     * Checks if the action was successful.
     *
     * @return true if successful, false otherwise
     */
    public boolean isSuccess() {
        return success;
    }

    /**
     * Checks if the action failed.
     *
     * @return true if failed, false otherwise
     */
    public boolean isFailure() {
        return !success;
    }

    /**
     * Gets the result data if present.
     *
     * @return Optional containing the data, or empty if no data
     */
    public Optional<T> getData() {
        return Optional.ofNullable(data);
    }

    /**
     * Gets the error message if present.
     *
     * @return Optional containing the error message, or empty if no error
     */
    public Optional<String> getErrorMessage() {
        return Optional.ofNullable(errorMessage);
    }

    /**
     * Gets metadata associated with this result.
     *
     * @return immutable map of metadata
     */
    public Map<String, Object> getMetadata() {
        return new HashMap<>(metadata);
    }

    /**
     * Gets a specific metadata value.
     *
     * @param key the metadata key
     * @return the metadata value, or null if not present
     */
    public Object getMetadata(String key) {
        return metadata.get(key);
    }

    /**
     * Checks if metadata contains a specific key.
     *
     * @param key the metadata key to check
     * @return true if the key exists, false otherwise
     */
    public boolean hasMetadata(String key) {
        return metadata.containsKey(key);
    }

    @Override
    public String toString() {
        return "ActionResult{" +
            "success=" + success +
            ", data=" + data +
            ", errorMessage='" + errorMessage + '\'' +
            ", metadata=" + metadata +
            '}';
    }
}
