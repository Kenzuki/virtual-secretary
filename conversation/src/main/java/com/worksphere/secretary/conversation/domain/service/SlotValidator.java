package com.worksphere.secretary.conversation.domain.service;

import com.worksphere.secretary.conversation.domain.model.ConversationSlot;
import com.worksphere.secretary.conversation.domain.model.Intent;
import com.worksphere.secretary.domain.core.Result;

import java.util.List;
import java.util.UUID;

/**
 * Domain service for validating conversation slots.
 * Validates that collected slots meet business rules and constraints.
 */
public interface SlotValidator {

    /**
     * Validates the given slots for the specified intent.
     *
     * @param tenantId the tenant ID
     * @param intent the conversation intent
     * @param slots the slots to validate
     * @return Result containing validated slots or error
     */
    Result<ConversationSlot> validateSlots(UUID tenantId, Intent intent, ConversationSlot slots);

    /**
     * Checks if the slots contain all required fields for the given intent.
     *
     * @param intent the conversation intent
     * @param slots the slots to check
     * @return true if all required slots are present
     */
    boolean hasRequiredSlots(Intent intent, ConversationSlot slots);

    /**
     * Gets the list of missing required slots for the given intent.
     *
     * @param intent the conversation intent
     * @param slots the slots to check
     * @return list of missing slot names
     */
    List<String> getMissingSlots(Intent intent, ConversationSlot slots);
}
