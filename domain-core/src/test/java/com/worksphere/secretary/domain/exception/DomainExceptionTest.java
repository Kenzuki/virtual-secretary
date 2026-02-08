package com.worksphere.secretary.domain.exception;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DomainExceptionTest {

    @Test
    @DisplayName("should propagate message")
    void shouldPropagateMessage() {
        DomainException exception = new DomainException("domain error occurred");

        assertThat(exception.getMessage()).isEqualTo("domain error occurred");
    }

    @Test
    @DisplayName("should propagate message and cause")
    void shouldPropagateMessageAndCause() {
        RuntimeException cause = new RuntimeException("root cause");
        DomainException exception = new DomainException("wrapped error", cause);

        assertThat(exception.getMessage()).isEqualTo("wrapped error");
        assertThat(exception.getCause()).isEqualTo(cause);
    }

    @Test
    @DisplayName("should be a RuntimeException")
    void shouldBeRuntimeException() {
        DomainException exception = new DomainException("test");

        assertThat(exception).isInstanceOf(RuntimeException.class);
    }
}
