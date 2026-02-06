package com.worksphere.secretary.telephony.util.builders;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Builder for creating action-specific metadata and test data.
 * <p>
 * Stage 10.2 - Phase 1: Test Utilities
 * <p>
 * Simplifies creation of action result metadata for tests, particularly:
 * - Booking results (appointment IDs, time slots)
 * - FAQ results (search methods, similarity scores)
 * - Availability results (available/unavailable slots, alternatives)
 * <p>
 * Example usage:
 * <pre>{@code
 * Map<String, String> bookingMetadata = ActionResultBuilder.bookingSuccess()
 *     .withAppointmentId("APPT-12345")
 *     .withDateTime("2026-02-07T14:00:00")
 *     .build();
 *
 * Map<String, String> faqMetadata = ActionResultBuilder.faqResult()
 *     .withSearchMethod("semantic")
 *     .withSimilarityScore(0.85)
 *     .withCategory("BUSINESS_HOURS")
 *     .build();
 * }</pre>
 */
public class ActionResultBuilder {
    private Map<String, String> metadata = new HashMap<>();

    private ActionResultBuilder() {
    }

    /**
     * Creates a builder for booking success metadata.
     */
    public static ActionResultBuilder bookingSuccess() {
        ActionResultBuilder builder = new ActionResultBuilder();
        builder.metadata.put("booking_status", "confirmed");
        return builder;
    }

    /**
     * Creates a builder for booking failure metadata.
     */
    public static ActionResultBuilder bookingFailure() {
        ActionResultBuilder builder = new ActionResultBuilder();
        builder.metadata.put("booking_status", "failed");
        return builder;
    }

    /**
     * Creates a builder for FAQ result metadata.
     */
    public static ActionResultBuilder faqResult() {
        return new ActionResultBuilder();
    }

    /**
     * Creates a builder for availability check metadata.
     */
    public static ActionResultBuilder availabilityCheck() {
        return new ActionResultBuilder();
    }

    /**
     * Creates a builder for no availability metadata.
     */
    public static ActionResultBuilder noAvailability() {
        ActionResultBuilder builder = new ActionResultBuilder();
        builder.metadata.put("availability", "unavailable");
        return builder;
    }

    /**
     * Adds appointment ID to metadata.
     */
    public ActionResultBuilder withAppointmentId(String appointmentId) {
        metadata.put("appointmentId", appointmentId);
        return this;
    }

    /**
     * Adds date/time to metadata.
     */
    public ActionResultBuilder withDateTime(String dateTime) {
        metadata.put("datetime_iso", dateTime);
        return this;
    }

    /**
     * Adds date/time to metadata using LocalDateTime.
     */
    public ActionResultBuilder withDateTime(LocalDateTime dateTime) {
        metadata.put("datetime_iso", dateTime.toString());
        return this;
    }

    /**
     * Adds service type to metadata.
     */
    public ActionResultBuilder withServiceType(String serviceType) {
        metadata.put("service_type", serviceType);
        return this;
    }

    /**
     * Adds search method to metadata (semantic, text, hybrid).
     */
    public ActionResultBuilder withSearchMethod(String searchMethod) {
        metadata.put("searchMethod", searchMethod);
        return this;
    }

    /**
     * Adds similarity score to metadata (for semantic search).
     */
    public ActionResultBuilder withSimilarityScore(double score) {
        metadata.put("similarityScore", String.valueOf(score));
        return this;
    }

    /**
     * Adds FAQ category to metadata.
     */
    public ActionResultBuilder withCategory(String category) {
        metadata.put("category", category);
        return this;
    }

    /**
     * Adds question to metadata.
     */
    public ActionResultBuilder withQuestion(String question) {
        metadata.put("question", question);
        return this;
    }

    /**
     * Adds availability status to metadata.
     */
    public ActionResultBuilder withAvailability(boolean available) {
        metadata.put("availability", available ? "available" : "unavailable");
        return this;
    }

    /**
     * Adds proposed time to metadata (for alternative slot suggestions).
     */
    public ActionResultBuilder withProposedTime(String proposedTime) {
        metadata.put("proposed_time", proposedTime);
        return this;
    }

    /**
     * Adds alternative times to metadata (comma-separated).
     */
    public ActionResultBuilder withAlternatives(String... alternatives) {
        metadata.put("alternatives", String.join(",", alternatives));
        return this;
    }

    /**
     * Adds alternative times to metadata from list.
     */
    public ActionResultBuilder withAlternatives(List<String> alternatives) {
        metadata.put("alternatives", String.join(",", alternatives));
        return this;
    }

    /**
     * Adds customer ID to metadata.
     */
    public ActionResultBuilder withCustomerId(String customerId) {
        metadata.put("customerId", customerId);
        return this;
    }

    /**
     * Adds existing customer flag to metadata.
     */
    public ActionResultBuilder withExistingCustomer(boolean existing) {
        metadata.put("existing_customer", String.valueOf(existing));
        return this;
    }

    /**
     * Adds confirmation sent flag to metadata.
     */
    public ActionResultBuilder withConfirmationSent(boolean sent) {
        metadata.put("confirmation_sent", String.valueOf(sent));
        return this;
    }

    /**
     * Adds custom metadata entry.
     */
    public ActionResultBuilder with(String key, String value) {
        metadata.put(key, value);
        return this;
    }

    /**
     * Adds multiple custom metadata entries.
     */
    public ActionResultBuilder withAll(Map<String, String> additionalMetadata) {
        metadata.putAll(additionalMetadata);
        return this;
    }

    /**
     * Builds the metadata map.
     */
    public Map<String, String> build() {
        return new HashMap<>(metadata);
    }
}
