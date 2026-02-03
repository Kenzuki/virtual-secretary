package com.worksphere.secretary.conversation.domain.service;

import com.worksphere.secretary.conversation.domain.model.ConversationContext;
import com.worksphere.secretary.conversation.domain.model.ConversationSlot;
import com.worksphere.secretary.conversation.domain.model.Intent;

import java.util.List;

/**
 * Domain service interface for slot-filling operations.
 * <p>
 * Manages the slot-filling process: identifying missing slots,
 * calculating completion percentage, determining slot priority,
 * and checking if slot-filling is complete.
 */
public interface SlotFillingEngine {

    /**
     * Identifies missing required slots for the given intent.
     *
     * @param intent       the conversation intent
     * @param currentSlots the currently filled slots
     * @return list of missing slot names (empty if all required slots are filled)
     */
    List<String> identifyMissingSlots(Intent intent, ConversationSlot currentSlots);

    /**
     * Calculates the percentage of required slots that have been filled.
     *
     * @param intent       the conversation intent
     * @param currentSlots the currently filled slots
     * @return completion percentage (0.0 to 1.0)
     */
    double calculateCompletionPercentage(Intent intent, ConversationSlot currentSlots);

    /**
     * Determines the next slot to request from the user based on priority.
     * <p>
     * Priority order for BOOK_APPOINTMENT:
     * 1. SERVICE_TYPE (4) - highest priority
     * 2. DATETIME_ISO (3)
     * 3. CUSTOMER_NAME (2)
     * 4. CUSTOMER_PHONE (1) - lowest priority
     *
     * @param missingSlots list of missing slot names
     * @param context      the conversation context
     * @return the name of the next slot to request, or null if no missing slots
     */
    String determineNextSlotToRequest(List<String> missingSlots, ConversationContext context);

    /**
     * Checks if all required slots for the intent have been filled.
     *
     * @param intent       the conversation intent
     * @param currentSlots the currently filled slots
     * @return true if slot-filling is complete, false otherwise
     */
    boolean isSlotFillingComplete(Intent intent, ConversationSlot currentSlots);
}
