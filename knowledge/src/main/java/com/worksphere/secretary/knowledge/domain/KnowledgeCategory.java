package com.worksphere.secretary.knowledge.domain;

import com.worksphere.secretary.domain.core.ValueObject;
import com.worksphere.secretary.domain.exception.ValidationException;
import org.jspecify.annotations.NonNull;

/**
 * Value Object representing a knowledge entry category.
 * Immutable and validated.
 */
public record KnowledgeCategory(String value) implements ValueObject {

    private static final int MAX_LENGTH = 100;
    private static final String VALIDATION_PATTERN = "^[a-zA-Z0-9_\\-/\\s]+$";

    public KnowledgeCategory {
        if (value == null || value.isBlank()) {
            throw new ValidationException("Category cannot be null or blank");
        }
        if (value.length() > MAX_LENGTH) {
            throw new ValidationException("Category cannot exceed " + MAX_LENGTH + " characters");
        }
        if (!value.matches(VALIDATION_PATTERN)) {
            throw new ValidationException("Category contains invalid characters. Allowed: letters, numbers, spaces, _, -, /");
        }
    }

    public static KnowledgeCategory of(String value) {
        return new KnowledgeCategory(value);
    }

    public static KnowledgeCategory general() {
        return new KnowledgeCategory("general");
    }

    @Override
    @NonNull
    public String toString() {
        return value;
    }
}