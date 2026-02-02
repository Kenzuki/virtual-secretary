package com.worksphere.secretary.conversation.domain.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class ConfidenceTest {

    @Test
    void shouldCreateConfidenceFromBigDecimal() {
        Confidence confidence = Confidence.of(BigDecimal.valueOf(0.75));

        assertThat(confidence.getScore()).isEqualByComparingTo(BigDecimal.valueOf(0.750));
        assertThat(confidence.asDouble()).isCloseTo(0.75, within(0.001));
    }

    @Test
    void shouldCreateConfidenceFromDouble() {
        Confidence confidence = Confidence.of(0.85);

        assertThat(confidence.asDouble()).isCloseTo(0.85, within(0.001));
    }

    @Test
    void shouldRoundToThreeDecimalPlaces() {
        Confidence confidence = Confidence.of(0.123456);

        assertThat(confidence.getScore()).isEqualByComparingTo(BigDecimal.valueOf(0.123));
    }

    @Test
    void shouldThrowExceptionWhenScoreIsNull() {
        assertThatThrownBy(() -> Confidence.of(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Confidence score cannot be null");
    }

    @Test
    void shouldThrowExceptionWhenScoreIsNegative() {
        assertThatThrownBy(() -> Confidence.of(-0.1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must be between 0.0 and 1.0");
    }

    @Test
    void shouldThrowExceptionWhenScoreIsGreaterThanOne() {
        assertThatThrownBy(() -> Confidence.of(1.1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must be between 0.0 and 1.0");
    }

    @Test
    void shouldAllowMinimumValue() {
        Confidence confidence = Confidence.of(0.0);

        assertThat(confidence.asDouble()).isCloseTo(0.0, within(0.001));
    }

    @Test
    void shouldAllowMaximumValue() {
        Confidence confidence = Confidence.of(1.0);

        assertThat(confidence.asDouble()).isCloseTo(1.0, within(0.001));
    }

    @Test
    void shouldCreateLowConfidence() {
        Confidence confidence = Confidence.low();

        assertThat(confidence.asDouble()).isCloseTo(0.0, within(0.001));
        assertThat(confidence.isLow()).isTrue();
    }

    @Test
    void shouldCreateMediumConfidence() {
        Confidence confidence = Confidence.medium();

        assertThat(confidence.asDouble()).isCloseTo(0.5, within(0.001));
        assertThat(confidence.isMedium()).isTrue();
    }

    @Test
    void shouldCreateHighConfidence() {
        Confidence confidence = Confidence.high();

        assertThat(confidence.asDouble()).isCloseTo(1.0, within(0.001));
        assertThat(confidence.isHigh()).isTrue();
    }

    @Test
    void shouldIdentifyHighConfidence() {
        assertThat(Confidence.of(0.8).isHigh()).isTrue();
        assertThat(Confidence.of(0.9).isHigh()).isTrue();
        assertThat(Confidence.of(1.0).isHigh()).isTrue();

        assertThat(Confidence.of(0.79).isHigh()).isFalse();
        assertThat(Confidence.of(0.5).isHigh()).isFalse();
    }

    @Test
    void shouldIdentifyMediumConfidence() {
        assertThat(Confidence.of(0.5).isMedium()).isTrue();
        assertThat(Confidence.of(0.6).isMedium()).isTrue();
        assertThat(Confidence.of(0.79).isMedium()).isTrue();

        assertThat(Confidence.of(0.8).isMedium()).isFalse();
        assertThat(Confidence.of(0.49).isMedium()).isFalse();
    }

    @Test
    void shouldIdentifyLowConfidence() {
        assertThat(Confidence.of(0.0).isLow()).isTrue();
        assertThat(Confidence.of(0.3).isLow()).isTrue();
        assertThat(Confidence.of(0.49).isLow()).isTrue();

        assertThat(Confidence.of(0.5).isLow()).isFalse();
        assertThat(Confidence.of(0.8).isLow()).isFalse();
    }

    @Test
    void shouldIdentifyAcceptableConfidence() {
        assertThat(Confidence.of(0.7).isAcceptable()).isTrue();
        assertThat(Confidence.of(0.8).isAcceptable()).isTrue();
        assertThat(Confidence.of(1.0).isAcceptable()).isTrue();

        assertThat(Confidence.of(0.69).isAcceptable()).isFalse();
        assertThat(Confidence.of(0.5).isAcceptable()).isFalse();
    }

    @Test
    void shouldImplementEqualsAndHashCode() {
        Confidence confidence1 = Confidence.of(0.75);
        Confidence confidence2 = Confidence.of(0.750);
        Confidence confidence3 = Confidence.of(0.8);

        assertThat(confidence1).isEqualTo(confidence2);
        assertThat(confidence1.hashCode()).isEqualTo(confidence2.hashCode());

        assertThat(confidence1).isNotEqualTo(confidence3);
    }

    @Test
    void shouldHaveReadableToString() {
        Confidence confidence = Confidence.of(0.753);

        assertThat(confidence.toString()).contains("0.753");
    }
}
