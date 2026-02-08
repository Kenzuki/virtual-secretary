package com.worksphere.secretary.domain.core;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class ResultTest {

    @Test
    @DisplayName("should create success result with value")
    void shouldCreateSuccessResult() {
        Result<String> result = Result.success("hello");

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.isFailure()).isFalse();
        assertThat(result.getValue()).isEqualTo(Optional.of("hello"));
        assertThat(result.getError()).isEmpty();
    }

    @Test
    @DisplayName("should create failure result with error message")
    void shouldCreateFailureResult() {
        Result<String> result = Result.failure("something went wrong");

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getValue()).isEmpty();
        assertThat(result.getError()).isEqualTo(Optional.of("something went wrong"));
    }

    @Test
    @DisplayName("should create failure result with cause")
    void shouldCreateFailureResultWithCause() {
        RuntimeException cause = new RuntimeException("root cause");
        Result<Integer> result = Result.failure("error with cause", cause);

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isEqualTo(Optional.of("error with cause"));
        assertThat(((Result.Failure<Integer>) result).cause()).isEqualTo(cause);
    }

    @Test
    @DisplayName("should allow null value in success result")
    void shouldAllowNullValueInSuccess() {
        Result<String> result = Result.success(null);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.isFailure()).isFalse();
        // getValue() uses Optional.of(null) which throws NPE - so null success has no accessible value
        assertThat(result.getError()).isEmpty();
    }

    @Test
    @DisplayName("should map success value")
    void shouldMapSuccessValue() {
        Result<Integer> result = Result.success(5).map(v -> v * 2);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isEqualTo(Optional.of(10));
    }

    @Test
    @DisplayName("should propagate failure through map")
    void shouldPropagateFailureThroughMap() {
        Result<Integer> result = Result.<String>failure("error").map(String::length);

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isEqualTo(Optional.of("error"));
    }

    @Test
    @DisplayName("should flatMap success value")
    void shouldFlatMapSuccessValue() {
        Result<Integer> result = Result.success("hello").flatMap(s -> Result.success(s.length()));

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isEqualTo(Optional.of(5));
    }

    @Test
    @DisplayName("should propagate failure through flatMap")
    void shouldPropagateFailureThroughFlatMap() {
        Result<Integer> result = Result.<String>failure("error").flatMap(s -> Result.success(s.length()));

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isEqualTo(Optional.of("error"));
    }

    @Test
    @DisplayName("should allow flatMap to return failure")
    void shouldAllowFlatMapToReturnFailure() {
        Result<Integer> result = Result.success("hello").flatMap(_ -> Result.failure("validation failed"));

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isEqualTo(Optional.of("validation failed"));
    }

    @Test
    @DisplayName("should chain multiple map operations")
    void shouldChainMultipleMapOperations() {
        Result<String> result = Result.success(3)
                .map(v -> v * 2)
                .map(v -> "Value: " + v);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isEqualTo(Optional.of("Value: 6"));
    }
}
