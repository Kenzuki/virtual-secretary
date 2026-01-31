package com.worksphere.secretary.knowledge.domain;

import com.worksphere.secretary.domain.exception.ValidationException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class KnowledgeCategoryTest {

    @Test
    void shouldCreateCategoryWithValidName() {
        // Given
        String categoryName = "general";

        // When
        KnowledgeCategory category = KnowledgeCategory.of(categoryName);

        // Then
        assertNotNull(category);
        assertEquals(categoryName, category.value());
    }

    @Test
    void shouldCreateGeneralCategory() {
        // When
        KnowledgeCategory category = KnowledgeCategory.general();

        // Then
        assertEquals("general", category.value());
    }

    @Test
    void shouldAcceptCategoryWithNumbers() {
        KnowledgeCategory category = KnowledgeCategory.of("faq123");
        assertEquals("faq123", category.value());
    }

    @Test
    void shouldAcceptCategoryWithUnderscores() {
        KnowledgeCategory category = KnowledgeCategory.of("business_hours");
        assertEquals("business_hours", category.value());
    }

    @Test
    void shouldAcceptCategoryWithHyphens() {
        KnowledgeCategory category = KnowledgeCategory.of("opening-hours");
        assertEquals("opening-hours", category.value());
    }

    @Test
    void shouldAcceptCategoryWithSlashes() {
        KnowledgeCategory category = KnowledgeCategory.of("services/pricing");
        assertEquals("services/pricing", category.value());
    }

    @Test
    void shouldAcceptCategoryWithSpaces() {
        KnowledgeCategory category = KnowledgeCategory.of("Business Hours");
        assertEquals("Business Hours", category.value());
    }

    @Test
    void shouldThrowExceptionForNullCategory() {
        assertThrows(ValidationException.class, () ->
            KnowledgeCategory.of(null)
        );
    }

    @Test
    void shouldThrowExceptionForBlankCategory() {
        assertThrows(ValidationException.class, () ->
            KnowledgeCategory.of("   ")
        );
    }

    @Test
    void shouldThrowExceptionForEmptyCategory() {
        assertThrows(ValidationException.class, () ->
            KnowledgeCategory.of("")
        );
    }

    @Test
    void shouldThrowExceptionForTooLongCategory() {
        // Given: 101 characters
        String longCategory = "a".repeat(101);

        // When & Then
        assertThrows(ValidationException.class, () ->
            KnowledgeCategory.of(longCategory)
        );
    }

    @Test
    void shouldAcceptMaxLengthCategory() {
        // Given: exactly 100 characters
        String maxCategory = "a".repeat(100);

        // When
        KnowledgeCategory category = KnowledgeCategory.of(maxCategory);

        // Then
        assertEquals(100, category.value().length());
    }

    @Test
    void shouldThrowExceptionForInvalidCharacters() {
        assertThrows(ValidationException.class, () ->
            KnowledgeCategory.of("invalid@category")
        );
    }

    @Test
    void shouldThrowExceptionForSpecialCharacters() {
        assertThrows(ValidationException.class, () ->
            KnowledgeCategory.of("category!#$%")
        );
    }

    @Test
    void shouldBeEqualForSameValue() {
        // Given
        KnowledgeCategory cat1 = KnowledgeCategory.of("general");
        KnowledgeCategory cat2 = KnowledgeCategory.of("general");

        // Then
        assertEquals(cat1, cat2);
        assertEquals(cat1.hashCode(), cat2.hashCode());
    }

    @Test
    void shouldNotBeEqualForDifferentValues() {
        // Given
        KnowledgeCategory cat1 = KnowledgeCategory.of("general");
        KnowledgeCategory cat2 = KnowledgeCategory.of("specific");

        // Then
        assertNotEquals(cat1, cat2);
    }

    @Test
    void shouldConvertToString() {
        // Given
        KnowledgeCategory category = KnowledgeCategory.of("test-category");

        // When
        String string = category.toString();

        // Then
        assertEquals("test-category", string);
    }
}