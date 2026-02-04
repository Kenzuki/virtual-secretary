package com.worksphere.secretary.conversation.domain.action;

import com.worksphere.secretary.conversation.domain.model.Conversation;
import com.worksphere.secretary.conversation.domain.model.ConversationSlot;
import com.worksphere.secretary.conversation.domain.model.Intent;
import com.worksphere.secretary.domain.common.TenantId;

import java.util.Map;
import java.util.Objects;

/**
 * Context object carrying information needed for action execution.
 * <p>
 * This immutable context object is passed to actions and contains:
 * - Tenant identification
 * - Current conversation state
 * - Intent being processed
 * - Collected slots (parameters)
 * <p>
 * Actions use this context to access the information they need to execute.
 */
public record ActionContext(
    TenantId tenantId,
    Conversation conversation,
    Intent intent,
    ConversationSlot slots
) {
    /**
     * Constructs an ActionContext with validation.
     *
     * @param tenantId     the tenant identifier (required)
     * @param conversation the current conversation (required)
     * @param intent       the current intent (required)
     * @param slots        the collected conversation slots (required)
     * @throws NullPointerException if any parameter is null
     */
    public ActionContext {
        Objects.requireNonNull(tenantId, "TenantId cannot be null");
        Objects.requireNonNull(conversation, "Conversation cannot be null");
        Objects.requireNonNull(intent, "Intent cannot be null");
        Objects.requireNonNull(slots, "ConversationSlot cannot be null");
    }

    /**
     * Gets a slot value by name.
     *
     * @param slotName the name of the slot
     * @return the slot value, or null if not present
     */
    public String getSlot(String slotName) {
        return slots.get(slotName).orElse(null);
    }

    /**
     * Gets all slots as a map.
     *
     * @return immutable map of all slot values
     */
    public Map<String, String> getAllSlots() {
        return slots.asMap();
    }

    /**
     * Checks if a specific slot is present.
     *
     * @param slotName the name of the slot to check
     * @return true if the slot exists and has a value, false otherwise
     */
    public boolean hasSlot(String slotName) {
        String value = getSlot(slotName);
        return value != null && !value.isBlank();
    }
}
