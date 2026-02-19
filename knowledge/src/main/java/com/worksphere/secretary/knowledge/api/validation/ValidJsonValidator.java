package com.worksphere.secretary.knowledge.api.validation;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class ValidJsonValidator implements ConstraintValidator<ValidJson, String> {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null) return true;       // null is allowed; use @NotNull separately if needed
        if (value.isBlank()) return false;    // blank string is not valid JSON
        try {
            OBJECT_MAPPER.readTree(value);
            return true;
        } catch (JsonProcessingException e) {
            return false;
        }
    }
}
