package com.worksphere.secretary.conversation.domain.model;

import com.worksphere.secretary.domain.core.ValueObject;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import java.util.Objects;

/**
 * Value object representing a conversation intent.
 * Immutable and embeddable in entities.
 */
@Embeddable
public final class Intent implements ValueObject {

    @Enumerated(EnumType.STRING)
    @Column(name = "intent_type")
    private IntentType type;

    @Column(name = "intent_description")
    private String description;

    protected Intent() {
        // Required by JPA
    }

    private Intent(IntentType type, String description) {
        this.type = Objects.requireNonNull(type, "Intent type cannot be null");
        this.description = description;
    }

    /**
     * Creates an intent with the given type and optional description.
     *
     * @param type the intent type
     * @param description optional description providing context
     * @return a new Intent instance
     */
    public static Intent of(IntentType type, String description) {
        return new Intent(type, description);
    }

    /**
     * Creates an intent with the given type and no description.
     *
     * @param type the intent type
     * @return a new Intent instance
     */
    public static Intent of(IntentType type) {
        return new Intent(type, null);
    }

    /**
     * Creates an UNKNOWN intent.
     *
     * @return an UNKNOWN intent instance
     */
    public static Intent unknown() {
        return new Intent(IntentType.UNKNOWN, null);
    }

    /**
     * @return the intent type
     */
    public IntentType getType() {
        return type;
    }

    /**
     * @return optional description providing context
     */
    public String getDescription() {
        return description;
    }

    /**
     * @return true if this is a booking-related intent (BOOK_APPOINTMENT, RESCHEDULE, CANCEL)
     */
    public boolean isBookingRelated() {
        return type == IntentType.BOOK_APPOINTMENT
                || type == IntentType.RESCHEDULE
                || type == IntentType.CANCEL;
    }

    /**
     * @return true if this intent requires slot filling
     */
    public boolean requiresSlotFilling() {
        return isBookingRelated();
    }

    /**
     * @return true if this intent should end the conversation
     */
    public boolean shouldEndConversation() {
        return type == IntentType.GOODBYE || type == IntentType.ESCALATE;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Intent intent = (Intent) o;
        return type == intent.type && Objects.equals(description, intent.description);
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, description);
    }

    @Override
    public String toString() {
        return description != null
                ? String.format("Intent{%s: %s}", type, description)
                : String.format("Intent{%s}", type);
    }
}
