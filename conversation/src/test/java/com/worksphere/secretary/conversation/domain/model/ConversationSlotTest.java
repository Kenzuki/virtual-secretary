package com.worksphere.secretary.conversation.domain.model;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ConversationSlotTest {

    @Test
    void shouldCreateEmptySlot() {
        ConversationSlot slot = ConversationSlot.empty();

        assertThat(slot.isEmpty()).isTrue();
        assertThat(slot.size()).isZero();
    }

    @Test
    void shouldCreateSlotFromMap() {
        Map<String, String> data = new HashMap<>();
        data.put("customer_name", "Jan Kowalski");
        data.put("service_type", "haircut");

        ConversationSlot slot = ConversationSlot.of(data);

        assertThat(slot.isEmpty()).isFalse();
        assertThat(slot.size()).isEqualTo(2);
        assertThat(slot.get("customer_name")).hasValue("Jan Kowalski");
        assertThat(slot.get("service_type")).hasValue("haircut");
    }

    @Test
    void shouldHandleNullMapAsEmpty() {
        ConversationSlot slot = ConversationSlot.of(null);

        assertThat(slot.isEmpty()).isTrue();
    }

    @Test
    void shouldGetValueWithDefault() {
        ConversationSlot slot = ConversationSlot.empty();

        assertThat(slot.getOrDefault("missing", "default")).isEqualTo("default");
    }

    @Test
    void shouldMergeSlots() {
        ConversationSlot slot1 = ConversationSlot.of(Map.of(
                "customer_name", "Jan Kowalski",
                "service_type", "haircut"
        ));

        ConversationSlot slot2 = ConversationSlot.of(Map.of(
                "service_type", "massage",  // Overwrites
                "preferred_time", "14:00"    // Adds new
        ));

        ConversationSlot merged = slot1.merge(slot2);

        assertThat(merged.size()).isEqualTo(3);
        assertThat(merged.get("customer_name")).hasValue("Jan Kowalski");
        assertThat(merged.get("service_type")).hasValue("massage");  // Overwritten
        assertThat(merged.get("preferred_time")).hasValue("14:00");
    }

    @Test
    void shouldReturnSameInstanceWhenMergingWithNull() {
        ConversationSlot slot = ConversationSlot.of(Map.of("key", "value"));
        ConversationSlot merged = slot.merge(null);

        assertThat(merged).isSameAs(slot);
    }

    @Test
    void shouldReturnSameInstanceWhenMergingWithEmpty() {
        ConversationSlot slot = ConversationSlot.of(Map.of("key", "value"));
        ConversationSlot merged = slot.merge(ConversationSlot.empty());

        assertThat(merged).isSameAs(slot);
    }

    @Test
    void shouldAddOrUpdateSlot() {
        ConversationSlot slot = ConversationSlot.of(Map.of("key1", "value1"));

        ConversationSlot updated = slot.with("key2", "value2");

        assertThat(updated.size()).isEqualTo(2);
        assertThat(updated.get("key1")).hasValue("value1");
        assertThat(updated.get("key2")).hasValue("value2");
    }

    @Test
    void shouldRemoveSlot() {
        ConversationSlot slot = ConversationSlot.of(Map.of(
                "key1", "value1",
                "key2", "value2"
        ));

        ConversationSlot updated = slot.without("key1");

        assertThat(updated.size()).isEqualTo(1);
        assertThat(updated.get("key1")).isEmpty();
        assertThat(updated.get("key2")).hasValue("value2");
    }

    @Test
    void shouldReturnSameInstanceWhenRemovingNonExistentKey() {
        ConversationSlot slot = ConversationSlot.of(Map.of("key", "value"));
        ConversationSlot updated = slot.without("nonexistent");

        assertThat(updated).isSameAs(slot);
    }

    @Test
    void shouldGetCustomerName() {
        ConversationSlot slot = ConversationSlot.of(Map.of(
                ConversationSlot.CUSTOMER_NAME, "Jan Kowalski"
        ));

        assertThat(slot.getCustomerName()).hasValue("Jan Kowalski");
    }

    @Test
    void shouldGetCustomerPhone() {
        ConversationSlot slot = ConversationSlot.of(Map.of(
                ConversationSlot.CUSTOMER_PHONE, "+48123456789"
        ));

        assertThat(slot.getCustomerPhone()).hasValue("+48123456789");
    }

    @Test
    void shouldGetCustomerEmail() {
        ConversationSlot slot = ConversationSlot.of(Map.of(
                ConversationSlot.CUSTOMER_EMAIL, "jan@example.com"
        ));

        assertThat(slot.getCustomerEmail()).hasValue("jan@example.com");
    }

    @Test
    void shouldGetServiceType() {
        ConversationSlot slot = ConversationSlot.of(Map.of(
                ConversationSlot.SERVICE_TYPE, "haircut"
        ));

        assertThat(slot.getServiceType()).hasValue("haircut");
    }

    @Test
    void shouldGetPreferredDate() {
        ConversationSlot slot = ConversationSlot.of(Map.of(
                ConversationSlot.PREFERRED_DATE, "2026-02-10"
        ));

        assertThat(slot.getPreferredDate()).hasValue("2026-02-10");
    }

    @Test
    void shouldGetPreferredTime() {
        ConversationSlot slot = ConversationSlot.of(Map.of(
                ConversationSlot.PREFERRED_TIME, "14:00"
        ));

        assertThat(slot.getPreferredTime()).hasValue("14:00");
    }

    @Test
    void shouldParseDateTimeISO() {
        ConversationSlot slot = ConversationSlot.of(Map.of(
                ConversationSlot.DATETIME_ISO, "2026-02-10T14:00:00"
        ));

        assertThat(slot.getDateTimeISO()).hasValue(LocalDateTime.of(2026, 2, 10, 14, 0));
    }

    @Test
    void shouldReturnEmptyForInvalidDateTimeISO() {
        ConversationSlot slot = ConversationSlot.of(Map.of(
                ConversationSlot.DATETIME_ISO, "invalid-date"
        ));

        assertThat(slot.getDateTimeISO()).isEmpty();
    }

    @Test
    void shouldCheckHasRequiredBookingSlots() {
        ConversationSlot complete = ConversationSlot.of(Map.of(
                ConversationSlot.CUSTOMER_NAME, "Jan Kowalski",
                ConversationSlot.CUSTOMER_PHONE, "+48123456789",
                ConversationSlot.SERVICE_TYPE, "haircut",
                ConversationSlot.DATETIME_ISO, "2026-02-10T14:00:00"
        ));

        assertThat(complete.hasRequiredBookingSlots()).isTrue();
    }

    @Test
    void shouldReturnFalseWhenMissingRequiredBookingSlots() {
        ConversationSlot incomplete = ConversationSlot.of(Map.of(
                ConversationSlot.CUSTOMER_NAME, "Jan Kowalski",
                ConversationSlot.SERVICE_TYPE, "haircut"
                // Missing phone and datetime
        ));

        assertThat(incomplete.hasRequiredBookingSlots()).isFalse();
    }

    @Test
    void shouldCheckHasContactInfo() {
        ConversationSlot withPhone = ConversationSlot.of(Map.of(
                ConversationSlot.CUSTOMER_PHONE, "+48123456789"
        ));
        ConversationSlot withEmail = ConversationSlot.of(Map.of(
                ConversationSlot.CUSTOMER_EMAIL, "jan@example.com"
        ));
        ConversationSlot withBoth = ConversationSlot.of(Map.of(
                ConversationSlot.CUSTOMER_PHONE, "+48123456789",
                ConversationSlot.CUSTOMER_EMAIL, "jan@example.com"
        ));
        ConversationSlot withNeither = ConversationSlot.of(Map.of(
                ConversationSlot.CUSTOMER_NAME, "Jan"
        ));

        assertThat(withPhone.hasContactInfo()).isTrue();
        assertThat(withEmail.hasContactInfo()).isTrue();
        assertThat(withBoth.hasContactInfo()).isTrue();
        assertThat(withNeither.hasContactInfo()).isFalse();
    }

    @Test
    void shouldReturnImmutableMap() {
        ConversationSlot slot = ConversationSlot.of(Map.of("key", "value"));
        Map<String, String> map = slot.asMap();

        assertThat(map).containsEntry("key", "value");

        // Verify immutability
        assertThat(map).isUnmodifiable();
    }

    @Test
    void shouldImplementEqualsAndHashCode() {
        ConversationSlot slot1 = ConversationSlot.of(Map.of("key", "value"));
        ConversationSlot slot2 = ConversationSlot.of(Map.of("key", "value"));
        ConversationSlot slot3 = ConversationSlot.of(Map.of("key", "different"));

        assertThat(slot1).isEqualTo(slot2);
        assertThat(slot1.hashCode()).isEqualTo(slot2.hashCode());

        assertThat(slot1).isNotEqualTo(slot3);
    }

    @Test
    void shouldHaveReadableToString() {
        ConversationSlot slot = ConversationSlot.of(Map.of("key", "value"));

        assertThat(slot.toString()).contains("key").contains("value");
    }
}
