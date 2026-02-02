package com.worksphere.secretary.conversation.domain.service;

import com.worksphere.secretary.conversation.domain.model.ConversationSlot;
import com.worksphere.secretary.conversation.domain.model.Intent;
import com.worksphere.secretary.conversation.domain.model.IntentType;
import com.worksphere.secretary.domain.core.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class DefaultSlotValidatorTest {

    private DefaultSlotValidator validator;
    private UUID tenantId;

    @BeforeEach
    void setUp() {
        validator = new DefaultSlotValidator();
        tenantId = UUID.randomUUID();
    }

    @Test
    void shouldValidateCompleteBookingSlots() {
        Intent intent = Intent.of(IntentType.BOOK_APPOINTMENT);
        ConversationSlot slots = ConversationSlot.of(Map.of(
                ConversationSlot.CUSTOMER_NAME, "Jan Kowalski",
                ConversationSlot.CUSTOMER_PHONE, "+48123456789",
                ConversationSlot.SERVICE_TYPE, "haircut",
                ConversationSlot.DATETIME_ISO, LocalDateTime.now().plusDays(1).toString()
        ));

        Result<ConversationSlot> result = validator.validateSlots(tenantId, intent, slots);

        assertThat(result.isSuccess()).isTrue();
    }

    @Test
    void shouldRejectInvalidPhoneNumber() {
        Intent intent = Intent.of(IntentType.BOOK_APPOINTMENT);
        ConversationSlot slots = ConversationSlot.of(Map.of(
                ConversationSlot.CUSTOMER_PHONE, "invalid-phone"
        ));

        Result<ConversationSlot> result = validator.validateSlots(tenantId, intent, slots);

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError().orElse("")).contains("Invalid phone number");
    }

    @Test
    void shouldRejectInvalidEmail() {
        Intent intent = Intent.of(IntentType.BOOK_APPOINTMENT);
        ConversationSlot slots = ConversationSlot.of(Map.of(
                ConversationSlot.CUSTOMER_EMAIL, "not-an-email"
        ));

        Result<ConversationSlot> result = validator.validateSlots(tenantId, intent, slots);

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError().orElse("")).contains("Invalid email format");
    }

    @Test
    void shouldAcceptValidEmail() {
        Intent intent = Intent.of(IntentType.INFO_QUERY);
        ConversationSlot slots = ConversationSlot.of(Map.of(
                ConversationSlot.CUSTOMER_EMAIL, "jan@example.com"
        ));

        Result<ConversationSlot> result = validator.validateSlots(tenantId, intent, slots);

        assertThat(result.isSuccess()).isTrue();
    }

    @Test
    void shouldRejectPastDateTime() {
        Intent intent = Intent.of(IntentType.BOOK_APPOINTMENT);
        ConversationSlot slots = ConversationSlot.of(Map.of(
                ConversationSlot.DATETIME_ISO, "2020-01-01T10:00:00"
        ));

        Result<ConversationSlot> result = validator.validateSlots(tenantId, intent, slots);

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError().orElse("")).contains("must be in the future");
    }

    @Test
    void shouldRejectMissingRequiredSlotsForBooking() {
        Intent intent = Intent.of(IntentType.BOOK_APPOINTMENT);
        ConversationSlot slots = ConversationSlot.of(Map.of(
                ConversationSlot.CUSTOMER_NAME, "Jan Kowalski"
                // Missing phone, service, datetime
        ));

        Result<ConversationSlot> result = validator.validateSlots(tenantId, intent, slots);

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError().orElse("")).contains("Missing required slots");
    }

    @Test
    void shouldIdentifyHasRequiredSlotsForBooking() {
        Intent intent = Intent.of(IntentType.BOOK_APPOINTMENT);

        ConversationSlot complete = ConversationSlot.of(Map.of(
                ConversationSlot.CUSTOMER_NAME, "Jan Kowalski",
                ConversationSlot.CUSTOMER_PHONE, "+48123456789",
                ConversationSlot.SERVICE_TYPE, "haircut",
                ConversationSlot.DATETIME_ISO, "2026-02-10T14:00:00"
        ));

        ConversationSlot incomplete = ConversationSlot.of(Map.of(
                ConversationSlot.CUSTOMER_NAME, "Jan Kowalski"
        ));

        assertThat(validator.hasRequiredSlots(intent, complete)).isTrue();
        assertThat(validator.hasRequiredSlots(intent, incomplete)).isFalse();
    }

    @Test
    void shouldIdentifyMissingSlotsForBooking() {
        Intent intent = Intent.of(IntentType.BOOK_APPOINTMENT);
        ConversationSlot slots = ConversationSlot.of(Map.of(
                ConversationSlot.CUSTOMER_NAME, "Jan Kowalski",
                ConversationSlot.SERVICE_TYPE, "haircut"
                // Missing phone and datetime
        ));

        List<String> missing = validator.getMissingSlots(intent, slots);

        assertThat(missing)
                .contains(ConversationSlot.CUSTOMER_PHONE)
                .contains(ConversationSlot.DATETIME_ISO)
                .hasSize(2);
    }

    @Test
    void shouldRequireContactInfoForReschedule() {
        Intent intent = Intent.of(IntentType.RESCHEDULE);

        ConversationSlot withPhone = ConversationSlot.of(Map.of(
                ConversationSlot.CUSTOMER_PHONE, "+48123456789"
        ));

        ConversationSlot withEmail = ConversationSlot.of(Map.of(
                ConversationSlot.CUSTOMER_EMAIL, "jan@example.com"
        ));

        ConversationSlot withNeither = ConversationSlot.empty();

        assertThat(validator.hasRequiredSlots(intent, withPhone)).isTrue();
        assertThat(validator.hasRequiredSlots(intent, withEmail)).isTrue();
        assertThat(validator.hasRequiredSlots(intent, withNeither)).isFalse();
    }

    @Test
    void shouldNotRequireSlotsForNonBookingIntents() {
        Intent greetingIntent = Intent.of(IntentType.GREETING);
        ConversationSlot emptySlots = ConversationSlot.empty();

        Result<ConversationSlot> result = validator.validateSlots(tenantId, greetingIntent, emptySlots);

        assertThat(result.isSuccess()).isTrue();
        assertThat(validator.hasRequiredSlots(greetingIntent, emptySlots)).isTrue();
        assertThat(validator.getMissingSlots(greetingIntent, emptySlots)).isEmpty();
    }

    @Test
    void shouldHandleNullIntent() {
        ConversationSlot slots = ConversationSlot.empty();

        Result<ConversationSlot> result = validator.validateSlots(tenantId, null, slots);

        assertThat(result.isSuccess()).isTrue();
        assertThat(validator.hasRequiredSlots(null, slots)).isTrue();
        assertThat(validator.getMissingSlots(null, slots)).isEmpty();
    }

    @Test
    void shouldAccumulateMultipleValidationErrors() {
        Intent intent = Intent.of(IntentType.BOOK_APPOINTMENT);
        ConversationSlot slots = ConversationSlot.of(Map.of(
                ConversationSlot.CUSTOMER_PHONE, "invalid",
                ConversationSlot.CUSTOMER_EMAIL, "not-email",
                ConversationSlot.DATETIME_ISO, "2020-01-01T10:00:00"
        ));

        Result<ConversationSlot> result = validator.validateSlots(tenantId, intent, slots);

        assertThat(result.isFailure()).isTrue();
        String error = result.getError().orElse("");
        assertThat(error).contains("Invalid phone");
        assertThat(error).contains("Invalid email");
        assertThat(error).contains("must be in the future");
    }
}
