package com.worksphere.secretary.knowledge.api.validation;

import com.worksphere.secretary.knowledge.api.dto.UpdateKnowledgeEntryRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ValidJsonValidatorTest {

    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            validator = factory.getValidator();
        }
    }

    // --- Direct validator tests via a simple wrapper record ---

    private record Wrapper(@ValidJson String metadata) {}

    @Test
    void nullMetadata_isValid() {
        Set<ConstraintViolation<Wrapper>> violations = validator.validate(new Wrapper(null));
        assertThat(violations).isEmpty();
    }

    @Test
    void validJsonObject_isValid() {
        Set<ConstraintViolation<Wrapper>> violations = validator.validate(new Wrapper("{\"k\":\"v\"}"));
        assertThat(violations).isEmpty();
    }

    @Test
    void validJsonArray_isValid() {
        Set<ConstraintViolation<Wrapper>> violations = validator.validate(new Wrapper("[\"a\",\"b\"]"));
        assertThat(violations).isEmpty();
    }

    @Test
    void validNestedJson_isValid() {
        Set<ConstraintViolation<Wrapper>> violations = validator.validate(new Wrapper("{\"nested\":{\"key\":42,\"arr\":[1,2,3]}}"));
        assertThat(violations).isEmpty();
    }

    @Test
    void missingClosingBrace_isInvalid() {
        Set<ConstraintViolation<Wrapper>> violations = validator.validate(new Wrapper("{\"key\":\"value\""));
        assertThat(violations).hasSize(1);
        assertThat(violations.iterator().next().getMessage()).isEqualTo("must be valid JSON");
    }

    @Test
    void plainNonJsonString_isInvalid() {
        Set<ConstraintViolation<Wrapper>> violations = validator.validate(new Wrapper("not-json"));
        assertThat(violations).hasSize(1);
        assertThat(violations.iterator().next().getMessage()).isEqualTo("must be valid JSON");
    }

    @Test
    void blankString_isInvalid() {
        Set<ConstraintViolation<Wrapper>> violations = validator.validate(new Wrapper("   "));
        assertThat(violations).hasSize(1);
        assertThat(violations.iterator().next().getMessage()).isEqualTo("must be valid JSON");
    }

    @Test
    void emptyString_isInvalid() {
        Set<ConstraintViolation<Wrapper>> violations = validator.validate(new Wrapper(""));
        assertThat(violations).hasSize(1);
        assertThat(violations.iterator().next().getMessage()).isEqualTo("must be valid JSON");
    }

    // --- Integration tests via UpdateKnowledgeEntryRequest ---

    @Test
    void updateRequest_withNullMetadata_isValid() {
        var request = new UpdateKnowledgeEntryRequest(null, null, null, null);
        Set<ConstraintViolation<UpdateKnowledgeEntryRequest>> violations = validator.validate(request);
        assertThat(violations).isEmpty();
    }

    @Test
    void updateRequest_withInvalidJsonMetadata_isInvalid() {
        var request = new UpdateKnowledgeEntryRequest(null, null, null, "{invalid");
        Set<ConstraintViolation<UpdateKnowledgeEntryRequest>> violations = validator.validate(request);
        assertThat(violations).hasSize(1);
        ConstraintViolation<UpdateKnowledgeEntryRequest> violation = violations.iterator().next();
        assertThat(violation.getPropertyPath().toString()).isEqualTo("metadata");
        assertThat(violation.getMessage()).isEqualTo("must be valid JSON");
    }

    @Test
    void updateRequest_withValidJsonMetadata_isValid() {
        var request = new UpdateKnowledgeEntryRequest(null, null, null, "{\"source\":\"test\"}");
        Set<ConstraintViolation<UpdateKnowledgeEntryRequest>> violations = validator.validate(request);
        assertThat(violations).isEmpty();
    }
}
