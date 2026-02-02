package com.worksphere.secretary.conversation.domain.model;

import com.worksphere.secretary.domain.core.ValueObject;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Value object representing confidence score (0.0 to 1.0).
 * Used for intent recognition and slot extraction confidence.
 * Immutable and embeddable in entities.
 */
@Embeddable
public final class Confidence implements ValueObject {

    private static final BigDecimal MIN_VALUE = BigDecimal.ZERO;
    private static final BigDecimal MAX_VALUE = BigDecimal.ONE;
    private static final int SCALE = 3;

    @Column(name = "confidence_score", precision = 4, scale = 3)
    private BigDecimal score;

    protected Confidence() {
        // Required by JPA
    }

    private Confidence(BigDecimal score) {
        if (score == null) {
            throw new IllegalArgumentException("Confidence score cannot be null");
        }
        if (score.compareTo(MIN_VALUE) < 0 || score.compareTo(MAX_VALUE) > 0) {
            throw new IllegalArgumentException(
                    String.format("Confidence score must be between 0.0 and 1.0, got: %s", score)
            );
        }
        this.score = score.setScale(SCALE, RoundingMode.HALF_UP);
    }

    /**
     * Creates a confidence score from a BigDecimal value.
     *
     * @param score the confidence score (0.0 to 1.0)
     * @return a new Confidence instance
     * @throws IllegalArgumentException if score is out of range
     */
    public static Confidence of(BigDecimal score) {
        return new Confidence(score);
    }

    /**
     * Creates a confidence score from a double value.
     *
     * @param score the confidence score (0.0 to 1.0)
     * @return a new Confidence instance
     * @throws IllegalArgumentException if score is out of range
     */
    public static Confidence of(double score) {
        return new Confidence(BigDecimal.valueOf(score));
    }

    /**
     * Creates a low confidence instance (0.0).
     *
     * @return a Confidence instance with score 0.0
     */
    public static Confidence low() {
        return new Confidence(MIN_VALUE);
    }

    /**
     * Creates a medium confidence instance (0.5).
     *
     * @return a Confidence instance with score 0.5
     */
    public static Confidence medium() {
        return new Confidence(BigDecimal.valueOf(0.5));
    }

    /**
     * Creates a high confidence instance (1.0).
     *
     * @return a Confidence instance with score 1.0
     */
    public static Confidence high() {
        return new Confidence(MAX_VALUE);
    }

    /**
     * @return the confidence score as BigDecimal
     */
    public BigDecimal getScore() {
        return score;
    }

    /**
     * @return the confidence score as double
     */
    public double asDouble() {
        return score.doubleValue();
    }

    /**
     * @return true if confidence is high (>= 0.8)
     */
    public boolean isHigh() {
        return score.compareTo(BigDecimal.valueOf(0.8)) >= 0;
    }

    /**
     * @return true if confidence is medium (>= 0.5 and < 0.8)
     */
    public boolean isMedium() {
        return score.compareTo(BigDecimal.valueOf(0.5)) >= 0
                && score.compareTo(BigDecimal.valueOf(0.8)) < 0;
    }

    /**
     * @return true if confidence is low (< 0.5)
     */
    public boolean isLow() {
        return score.compareTo(BigDecimal.valueOf(0.5)) < 0;
    }

    /**
     * @return true if confidence is acceptable for actions (>= 0.7)
     */
    public boolean isAcceptable() {
        return score.compareTo(BigDecimal.valueOf(0.7)) >= 0;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Confidence that = (Confidence) o;
        return Objects.equals(score, that.score);
    }

    @Override
    public int hashCode() {
        return Objects.hash(score);
    }

    @Override
    public String toString() {
        return String.format("Confidence{%.3f}", score);
    }
}
