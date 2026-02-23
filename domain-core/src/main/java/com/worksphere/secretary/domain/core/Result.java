package com.worksphere.secretary.domain.core;

import java.util.Optional;
import java.util.function.Function;

/**
 * Result type for representing success or failure without exceptions.
 * Inspired by functional programming patterns.
 */
public sealed interface Result<T> permits Result.Success, Result.Failure {

    record Success<T>(T value) implements Result<T> {
    }

    record Failure<T>(String error, Throwable cause) implements Result<T> {
        public Failure(String error) {
            this(error, null);
        }
    }

    static <T> Result<T> success(T value) {
        return new Success<>(value);
    }

    static <T> Result<T> failure(String error) {
        return new Failure<>(error);
    }

    static <T> Result<T> failure(String error, Throwable cause) {
        return new Failure<>(error, cause);
    }

    default boolean isSuccess() {
        return this instanceof Success;
    }

    default boolean isFailure() {
        return this instanceof Failure;
    }

    default Optional<T> getValue() {
        return this instanceof Success<T>(T value) ? Optional.ofNullable(value) : Optional.empty();
    }

    default Optional<String> getError() {
        return this instanceof Failure<T> f ? Optional.of(f.error()) : Optional.empty();
    }

    @SuppressWarnings("unchecked")
    default <U> Result<U> map(Function<T, U> mapper) {
        if (this instanceof Success<T>(T value)) {
            return success(mapper.apply(value));
        }
        return (Result<U>) this;
    }

    @SuppressWarnings("unchecked")
    default <U> Result<U> flatMap(Function<T, Result<U>> mapper) {
        if (this instanceof Success<T>(T value)) {
            return mapper.apply(value);
        }
        return (Result<U>) this;
    }
}
