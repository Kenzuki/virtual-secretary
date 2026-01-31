package com.worksphere.secretary.infrastructure.web;

import com.worksphere.secretary.domain.exception.DomainException;
import com.worksphere.secretary.domain.exception.ValidationException;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GlobalExceptionHandlerTest {

    @Mock
    private HttpServletRequest request;

    private final GlobalExceptionHandler exceptionHandler = new GlobalExceptionHandler();

    @Test
    void handleValidationException_WithXssPayload_SanitizesMessage() {
        String xssPayload = "<script>alert('xss')</script>";
        when(request.getRequestURI()).thenReturn("/api/test");

        ValidationException ex = new ValidationException(xssPayload);
        ResponseEntity<ErrorResponse> response = exceptionHandler.handleValidationException(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().message()).contains("&lt;script&gt;");
        assertThat(response.getBody().message()).doesNotContain("<script>");
    }

    @Test
    void handleValidationException_WithXssInUri_SanitizesPath() {
        String xssPayload = "<img src=x onerror=alert('xss')>";
        when(request.getRequestURI()).thenReturn("/api/" + xssPayload);

        ValidationException ex = new ValidationException("Test error");
        ResponseEntity<ErrorResponse> response = exceptionHandler.handleValidationException(ex, request);

        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().path()).contains("&lt;img");
        assertThat(response.getBody().path()).doesNotContain("<img");
    }

    @Test
    void handleDomainException_WithXssPayload_SanitizesMessage() {
        String xssPayload = "<script>alert('domain')</script>";
        when(request.getRequestURI()).thenReturn("/api/test");

        DomainException ex = new DomainException(xssPayload);
        ResponseEntity<ErrorResponse> response = exceptionHandler.handleDomainException(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().message()).contains("&lt;script&gt;");
        assertThat(response.getBody().message()).doesNotContain("<script>");
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void handleTypeMismatch_WithXssInParameterName_SanitizesParameterName() {
        String xssParameterName = "<script>alert('xss')</script>";
        when(request.getRequestURI()).thenReturn("/api/test");

        MethodArgumentTypeMismatchException ex = mock(MethodArgumentTypeMismatchException.class);
        when(ex.getName()).thenReturn(xssParameterName);
        when(ex.getRequiredType()).thenReturn((Class) Integer.class);

        ResponseEntity<ErrorResponse> response = exceptionHandler.handleTypeMismatch(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().message()).contains("&lt;script&gt;");
        assertThat(response.getBody().message()).doesNotContain("<script>");
    }

    @Test
    void handleIllegalArgument_WithXssPayload_SanitizesMessage() {
        String xssPayload = "<img src=x onerror=alert('xss')>";
        when(request.getRequestURI()).thenReturn("/api/test");

        IllegalArgumentException ex = new IllegalArgumentException(xssPayload);
        ResponseEntity<ErrorResponse> response = exceptionHandler.handleIllegalArgument(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().message()).contains("&lt;img");
        assertThat(response.getBody().message()).doesNotContain("<img");
    }

    @Test
    void handleGenericException_WithXssInUri_SanitizesPath() {
        String xssPayload = "<script>document.cookie</script>";
        when(request.getRequestURI()).thenReturn("/api/" + xssPayload);

        Exception ex = new RuntimeException("Unexpected error");
        ResponseEntity<ErrorResponse> response = exceptionHandler.handleGenericException(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().path()).contains("&lt;script&gt;");
        assertThat(response.getBody().path()).doesNotContain("<script>");
    }

    @Test
    void handleValidationException_WithMultipleXssVectors_SanitizesAll() {
        String xssInMessage = "'; alert('xss'); var x='";
        when(request.getRequestURI()).thenReturn("/api/test");

        ValidationException ex = new ValidationException(xssInMessage);
        ResponseEntity<ErrorResponse> response = exceptionHandler.handleValidationException(ex, request);

        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().message()).contains("&#39;");
        assertThat(response.getBody().message()).doesNotContain("'");
    }

    @Test
    void handleDomainException_WithNullMessage_HandlesGracefully() {
        when(request.getRequestURI()).thenReturn("/api/test");

        DomainException ex = new DomainException(null);
        ResponseEntity<ErrorResponse> response = exceptionHandler.handleDomainException(ex, request);

        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().message()).isNull();
    }

    @Test
    void handleValidationException_WithSafeInput_RemainsUnchanged() {
        String safeMessage = "This is a safe validation message";
        when(request.getRequestURI()).thenReturn("/api/test");

        ValidationException ex = new ValidationException(safeMessage);
        ResponseEntity<ErrorResponse> response = exceptionHandler.handleValidationException(ex, request);

        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().message()).isEqualTo(safeMessage);
    }
}
