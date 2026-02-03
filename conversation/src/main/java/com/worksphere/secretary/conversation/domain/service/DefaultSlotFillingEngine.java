package com.worksphere.secretary.conversation.domain.service;

import com.worksphere.secretary.conversation.domain.model.ConversationContext;
import com.worksphere.secretary.conversation.domain.model.ConversationSlot;
import com.worksphere.secretary.conversation.domain.model.Intent;
import com.worksphere.secretary.conversation.domain.model.IntentType;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Default implementation of SlotFillingEngine.
 * <p>
 * Manages slot-filling logic with priority-based slot ordering.
 * Priority order for BOOK_APPOINTMENT:
 * - SERVICE_TYPE (4) - highest priority
 * - DATETIME_ISO (3)
 * - CUSTOMER_NAME (2)
 * - CUSTOMER_PHONE (1) - lowest priority
 */
public class DefaultSlotFillingEngine implements SlotFillingEngine {

    // Required slots for each intent type
    private static final Map<IntentType, List<String>> REQUIRED_SLOTS = Map.of(
        IntentType.BOOK_APPOINTMENT, List.of(
            ConversationSlot.SERVICE_TYPE,
            ConversationSlot.DATETIME_ISO,
            ConversationSlot.CUSTOMER_NAME,
            ConversationSlot.CUSTOMER_PHONE
        ),
        IntentType.RESCHEDULE, List.of(
            ConversationSlot.DATETIME_ISO,
            ConversationSlot.CUSTOMER_PHONE
        ),
        IntentType.CANCEL, List.of(
            ConversationSlot.CUSTOMER_PHONE
        )
    );

    // Slot priority for BOOK_APPOINTMENT (higher number = higher priority)
    private static final Map<String, Integer> SLOT_PRIORITY = Map.of(
        ConversationSlot.SERVICE_TYPE, 4,
        ConversationSlot.DATETIME_ISO, 3,
        ConversationSlot.CUSTOMER_NAME, 2,
        ConversationSlot.CUSTOMER_PHONE, 1
    );

    @Override
    public List<String> identifyMissingSlots(Intent intent, ConversationSlot currentSlots) {
        if (intent == null || currentSlots == null) {
            return Collections.emptyList();
        }

        List<String> requiredSlots = REQUIRED_SLOTS.getOrDefault(intent.getType(), Collections.emptyList());

        return requiredSlots.stream()
            .filter(slotName -> currentSlots.get(slotName).isEmpty())
            .collect(Collectors.toList());
    }

    @Override
    public double calculateCompletionPercentage(Intent intent, ConversationSlot currentSlots) {
        if (intent == null || currentSlots == null) {
            return 0.0;
        }

        List<String> requiredSlots = REQUIRED_SLOTS.getOrDefault(intent.getType(), Collections.emptyList());

        if (requiredSlots.isEmpty()) {
            return 1.0; // No slots required = 100% complete
        }

        long filledCount = requiredSlots.stream()
            .filter(slotName -> currentSlots.get(slotName).isPresent())
            .count();

        return (double) filledCount / requiredSlots.size();
    }

    @Override
    public String determineNextSlotToRequest(List<String> missingSlots, ConversationContext context) {
        if (missingSlots == null || missingSlots.isEmpty()) {
            return null;
        }

        // Return the missing slot with the highest priority
        return missingSlots.stream()
            .max(Comparator.comparingInt(slotName -> SLOT_PRIORITY.getOrDefault(slotName, 0)))
            .orElse(missingSlots.getFirst()); // Fallback to first if no priority defined
    }

    @Override
    public boolean isSlotFillingComplete(Intent intent, ConversationSlot currentSlots) {
        return identifyMissingSlots(intent, currentSlots).isEmpty();
    }
}
