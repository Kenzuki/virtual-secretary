package com.worksphere.secretary.domain.exception;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ValidationExceptionTest {

    @Test
    @DisplayName("should propagate message")
    void shouldPropagateMessage() {
        ValidationException exception = new ValidationException("field is required");

        assertThat(exception.getMessage()).isEqualTo("field is required");
    }

    @Test
    @DisplayName("should propagate message and cause")
    void shouldPropagateMessageAndCause() {
        IllegalArgumentException cause = new IllegalArgumentException("invalid format");
        ValidationException exception = new ValidationException("validation failed", cause);

        assertThat(exception.getMessage()).isEqualTo("validation failed");
        assertThat(exception.getCause()).isEqualTo(cause);
    }

    @Test
    @DisplayName("should extend DomainException")
    void shouldExtendDomainException() {
        ValidationException exception = new ValidationException("test");

        assertThat(exception).isInstanceOf(DomainException.class);
    }

    @Test
    @DisplayName("should be a RuntimeException")
    void shouldBeRuntimeException() {
        ValidationException exception = new ValidationException("test");

        assertThat(exception).isInstanceOf(RuntimeException.class);
    }
}
