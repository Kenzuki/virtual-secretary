package com.worksphere.secretary.conversation.domain.service;

import com.worksphere.secretary.conversation.domain.model.CallerId;
import com.worksphere.secretary.conversation.domain.model.ConversationSlot;
import com.worksphere.secretary.conversation.domain.model.Intent;
import com.worksphere.secretary.conversation.domain.model.IntentType;
import com.worksphere.secretary.domain.core.Result;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.Period;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Default implementation of SlotValidator.
 * Validates slots against business rules for each intent type.
 */
@Service
public class DefaultSlotValidator implements SlotValidator {

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
    );

    private static final Duration MIN_BOOKING_NOTICE = Duration.ofMinutes(15);
    private static final Period MAX_BOOKING_HORIZON = Period.ofYears(1);

    private final Clock clock;

    public DefaultSlotValidator(Clock clock) {
        this.clock = clock;
    }

    @Override
    public Result<ConversationSlot> validateSlots(UUID tenantId, Intent intent, ConversationSlot slots) {
        if (intent == null || !intent.requiresSlotFilling()) {
            return Result.success(slots);
        }

        List<String> errors = new ArrayList<>();

        // Validate phone number if present
        slots.getCustomerPhone().ifPresent(phone -> {
            try {
                CallerId.of(phone);
            } catch (IllegalArgumentException e) {
                errors.add("Invalid phone number format: " + e.getMessage());
            }
        });

        // Validate email if present
        slots.getCustomerEmail().ifPresent(email -> {
            if (!EMAIL_PATTERN.matcher(email).matches()) {
                errors.add("Invalid email format: " + email);
            }
        });

        // Validate datetime if present
        slots.getDateTimeISO().ifPresent(dateTime -> {
            LocalDateTime now = LocalDateTime.now(clock);
            if (!dateTime.isAfter(now.plus(MIN_BOOKING_NOTICE))) {
                errors.add("DateTime must be at least 15 minutes in the future: " + dateTime);
            } else if (dateTime.isAfter(now.plus(MAX_BOOKING_HORIZON))) {
                errors.add("DateTime cannot be more than 1 year in the future: " + dateTime);
            }
        });

        // Check for required slots based on intent
        if (intent.getType() == IntentType.BOOK_APPOINTMENT) {
            List<String> missing = getMissingSlots(intent, slots);
            if (!missing.isEmpty()) {
                errors.add("Missing required slots: " + String.join(", ", missing));
            }
        }

        if (!errors.isEmpty()) {
            return Result.failure(String.join("; ", errors));
        }

        return Result.success(slots);
    }

    @Override
    public boolean hasRequiredSlots(Intent intent, ConversationSlot slots) {
        if (intent == null || !intent.requiresSlotFilling()) {
            return true;
        }

        return switch (intent.getType()) {
            case BOOK_APPOINTMENT -> slots.hasRequiredBookingSlots();
            case RESCHEDULE, CANCEL -> slots.hasContactInfo();  // Need to identify customer
            default -> true;
        };
    }

    @Override
    public List<String> getMissingSlots(Intent intent, ConversationSlot slots) {
        if (intent == null || !intent.requiresSlotFilling()) {
            return List.of();
        }

        List<String> missing = new ArrayList<>();

        switch (intent.getType()) {
            case BOOK_APPOINTMENT -> {
                if (slots.getCustomerName().isEmpty()) {
                    missing.add(ConversationSlot.CUSTOMER_NAME);
                }
                if (slots.getCustomerPhone().isEmpty()) {
                    missing.add(ConversationSlot.CUSTOMER_PHONE);
                }
                if (slots.getServiceType().isEmpty()) {
                    missing.add(ConversationSlot.SERVICE_TYPE);
                }
                if (slots.getDateTimeISO().isEmpty()) {
                    missing.add(ConversationSlot.DATETIME_ISO);
                }
            }
            case RESCHEDULE, CANCEL -> {
                if (slots.getCustomerPhone().isEmpty() && slots.getCustomerEmail().isEmpty()) {
                    missing.add("contact_info (phone or email)");
                }
            }
        }

        return missing;
    }
}
