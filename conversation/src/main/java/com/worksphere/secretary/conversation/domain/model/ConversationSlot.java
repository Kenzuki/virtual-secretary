package com.worksphere.secretary.conversation.domain.model;

import com.worksphere.secretary.domain.core.ValueObject;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Value object representing conversation slots for slot-filling.
 * Encapsulates extracted information from user utterances.
 * Immutable wrapper around a Map with typed accessors.
 */
public final class ConversationSlot implements ValueObject {

    private static final Logger logger = LoggerFactory.getLogger(ConversationSlot.class);

    // Standard slot keys
    public static final String CUSTOMER_NAME = "customer_name";
    public static final String CUSTOMER_PHONE = "customer_phone";
    public static final String CUSTOMER_EMAIL = "customer_email";
    public static final String SERVICE_TYPE = "service_type";
    public static final String PREFERRED_DATE = "preferred_date";
    public static final String PREFERRED_TIME = "preferred_time";
    public static final String DATETIME_ISO = "datetime_iso";

    private final Map<String, String> slots;

    private ConversationSlot(Map<String, String> slots) {
        this.slots = Map.copyOf(slots);
    }

    /**
     * Creates an empty slot collection.
     *
     * @return an empty ConversationSlot instance
     */
    public static ConversationSlot empty() {
        return new ConversationSlot(Collections.emptyMap());
    }

    /**
     * Creates a slot collection from a map.
     *
     * @param slots the slot map (key-value pairs)
     * @return a new ConversationSlot instance
     */
    public static ConversationSlot of(Map<String, String> slots) {
        return new ConversationSlot(slots != null ? slots : Collections.emptyMap());
    }

    /**
     * Gets a slot value by key.
     *
     * @param key the slot key
     * @return Optional containing the value if present
     */
    public Optional<String> get(String key) {
        return Optional.ofNullable(slots.get(key));
    }

    /**
     * Gets a slot value by key with a default value.
     *
     * @param key the slot key
     * @param defaultValue the default value if key is not present
     * @return the slot value or default
     */
    public String getOrDefault(String key, String defaultValue) {
        return slots.getOrDefault(key, defaultValue);
    }

    /**
     * @return true if slots are empty
     */
    public boolean isEmpty() {
        return slots.isEmpty();
    }

    /**
     * @return the number of slots
     */
    public int size() {
        return slots.size();
    }

    /**
     * @return immutable map of all slots
     */
    public Map<String, String> asMap() {
        return slots;
    }

    /**
     * Merges this slot collection with another, with the other taking precedence.
     *
     * @param other the other slot collection
     * @return a new ConversationSlot with merged values
     */
    public ConversationSlot merge(ConversationSlot other) {
        if (other == null || other.isEmpty()) {
            return this;
        }
        Map<String, String> merged = new HashMap<>(this.slots);
        merged.putAll(other.slots);
        return new ConversationSlot(merged);
    }

    /**
     * Adds or updates a slot value.
     *
     * @param key the slot key
     * @param value the slot value
     * @return a new ConversationSlot with the updated value
     */
    public ConversationSlot with(String key, String value) {
        Map<String, String> updated = new HashMap<>(this.slots);
        updated.put(key, value);
        return new ConversationSlot(updated);
    }

    /**
     * Removes a slot by key.
     *
     * @param key the slot key to remove
     * @return a new ConversationSlot without the specified key
     */
    public ConversationSlot without(String key) {
        if (!slots.containsKey(key)) {
            return this;
        }
        Map<String, String> updated = new HashMap<>(this.slots);
        updated.remove(key);
        return new ConversationSlot(updated);
    }

    // Typed accessors for common slots

    /**
     * @return the customer name if present
     */
    public Optional<String> getCustomerName() {
        return get(CUSTOMER_NAME);
    }

    /**
     * @return the customer phone if present
     */
    public Optional<String> getCustomerPhone() {
        return get(CUSTOMER_PHONE);
    }

    /**
     * @return the customer email if present
     */
    public Optional<String> getCustomerEmail() {
        return get(CUSTOMER_EMAIL);
    }

    /**
     * @return the service type if present
     */
    public Optional<String> getServiceType() {
        return get(SERVICE_TYPE);
    }

    /**
     * @return the preferred date if present
     */
    public Optional<String> getPreferredDate() {
        return get(PREFERRED_DATE);
    }

    /**
     * @return the preferred time if present
     */
    public Optional<String> getPreferredTime() {
        return get(PREFERRED_TIME);
    }

    /**
     * @return the datetime in ISO format if present
     */
    public Optional<LocalDateTime> getDateTimeISO() {
        return get(DATETIME_ISO).flatMap(this::parseDateTime);
    }

    private Optional<LocalDateTime> parseDateTime(String isoString) {
        try {
            return Optional.of(LocalDateTime.parse(isoString, DateTimeFormatter.ISO_DATE_TIME));
        } catch (DateTimeParseException e) {
            logger.warn("Failed to parse datetime_iso slot value '{}': {}", isoString, e.getMessage());
            return Optional.empty();
        }
    }

    /**
     * @return true if has required slots for booking (name, phone, service, datetime)
     */
    public boolean hasRequiredBookingSlots() {
        return getCustomerName().isPresent()
                && getCustomerPhone().isPresent()
                && getServiceType().isPresent()
                && getDateTimeISO().isPresent();
    }

    /**
     * @return true if has at least one contact method (phone or email)
     */
    public boolean hasContactInfo() {
        return getCustomerPhone().isPresent() || getCustomerEmail().isPresent();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ConversationSlot that = (ConversationSlot) o;
        return Objects.equals(slots, that.slots);
    }

    @Override
    public int hashCode() {
        return Objects.hash(slots);
    }

    @Override
    public String toString() {
        return "ConversationSlot" + slots;
    }
}
