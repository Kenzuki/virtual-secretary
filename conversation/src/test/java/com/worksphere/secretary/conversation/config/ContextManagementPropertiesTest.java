package com.worksphere.secretary.conversation.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for ContextManagementProperties.
 */
class ContextManagementPropertiesTest {

    @Test
    void shouldHaveDefaultValues() {
        ContextManagementProperties properties = new ContextManagementProperties();

        assertThat(properties.getMaxInputTokens()).isEqualTo(191_808);
        assertThat(properties.getSafetyMargin()).isEqualTo(0.8);
        assertThat(properties.isEnableTruncation()).isTrue();
        assertThat(properties.isEnableTracking()).isTrue();
    }

    @Test
    void shouldCalculateTargetTokenCount() {
        ContextManagementProperties properties = new ContextManagementProperties();

        int target = properties.getTargetTokenCount();

        // 191808 * 0.8 = 153446.4 → 153446
        assertThat(target).isEqualTo(153_446);
    }

    @Test
    void shouldAllowCustomMaxInputTokens() {
        ContextManagementProperties properties = new ContextManagementProperties();

        properties.setMaxInputTokens(100_000);

        assertThat(properties.getMaxInputTokens()).isEqualTo(100_000);
    }

    @Test
    void shouldRejectNegativeMaxInputTokens() {
        ContextManagementProperties properties = new ContextManagementProperties();

        assertThatThrownBy(() -> properties.setMaxInputTokens(0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must be positive");
    }

    @Test
    void shouldAllowCustomSafetyMargin() {
        ContextManagementProperties properties = new ContextManagementProperties();

        properties.setSafetyMargin(0.9);

        assertThat(properties.getSafetyMargin()).isEqualTo(0.9);
    }

    @Test
    void shouldRejectSafetyMarginBelowZero() {
        ContextManagementProperties properties = new ContextManagementProperties();

        assertThatThrownBy(() -> properties.setSafetyMargin(-0.1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("between 0.0 and 1.0");
    }

    @Test
    void shouldRejectSafetyMarginAboveOne() {
        ContextManagementProperties properties = new ContextManagementProperties();

        assertThatThrownBy(() -> properties.setSafetyMargin(1.5))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("between 0.0 and 1.0");
    }

    @Test
    void shouldAllowTogglingTruncation() {
        ContextManagementProperties properties = new ContextManagementProperties();

        properties.setEnableTruncation(false);

        assertThat(properties.isEnableTruncation()).isFalse();
    }

    @Test
    void shouldAllowTogglingTracking() {
        ContextManagementProperties properties = new ContextManagementProperties();

        properties.setEnableTracking(false);

        assertThat(properties.isEnableTracking()).isFalse();
    }

    @Test
    void shouldCalculateTargetWithCustomValues() {
        ContextManagementProperties properties = new ContextManagementProperties();

        properties.setMaxInputTokens(100_000);
        properties.setSafetyMargin(0.5);

        int target = properties.getTargetTokenCount();

        assertThat(target).isEqualTo(50_000);
    }
}
