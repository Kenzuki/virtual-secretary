package com.worksphere.secretary.telephony.util.fixtures;

import com.worksphere.secretary.conversation.domain.model.CallerId;
import com.worksphere.secretary.conversation.domain.model.Conversation;
import com.worksphere.secretary.conversation.domain.model.ConversationState;

import java.util.UUID;

/**
 * Test fixtures for creating pre-configured conversation objects.
 * <p>
 * Stage 10.2 - Phase 1: Test Utilities
 * <p>
 * Provides factory methods for common conversation scenarios in different states.
 * Note: For tests that need to verify slot handling, use the actual conversation
 * service APIs rather than pre-filling slots.
 * <p>
 * Example usage:
 * <pre>{@code
 * Conversation bookingConv = ConversationTestFixtures.bookingConversation(
 *     tenantId,
 *     CallerId.of("+48123456789")
 * );
 * }</pre>
 */
public class ConversationTestFixtures {

    /**
     * Creates a conversation in SLOT_FILLING state for booking scenarios.
     *
     * @param tenantId the tenant ID
     * @param callerId the caller's phone number
     * @return a conversation ready for slot filling
     */
    public static Conversation bookingConversation(UUID tenantId, CallerId callerId) {
        Conversation conversation = Conversation.start(tenantId, callerId);
        conversation.transitionTo(ConversationState.SLOT_FILLING);
        return conversation;
    }

    /**
     * Creates a conversation in INFO_QUERY state for FAQ scenarios.
     *
     * @param tenantId the tenant ID
     * @param callerId the caller's phone number
     * @return a conversation ready for information queries
     */
    public static Conversation faqConversation(UUID tenantId, CallerId callerId) {
        Conversation conversation = Conversation.start(tenantId, callerId);
        conversation.transitionTo(ConversationState.INFO_QUERY);
        return conversation;
    }

    /**
     * Creates a conversation in ESCALATION state.
     *
     * @param tenantId the tenant ID
     * @param callerId the caller's phone number
     * @return a conversation ready for escalation
     */
    public static Conversation escalationConversation(UUID tenantId, CallerId callerId) {
        Conversation conversation = Conversation.start(tenantId, callerId);
        conversation.transitionTo(ConversationState.ESCALATION);
        return conversation;
    }

    /**
     * Creates a conversation in GREETING state (default initial state).
     *
     * @param tenantId the tenant ID
     * @param callerId the caller's phone number
     * @return a conversation in greeting state
     */
    public static Conversation greetingConversation(UUID tenantId, CallerId callerId) {
        return Conversation.start(tenantId, callerId);
    }

    /**
     * Creates a conversation in CONFIRMATION state.
     *
     * @param tenantId the tenant ID
     * @param callerId the caller's phone number
     * @return a conversation in confirmation state
     */
    public static Conversation confirmationConversation(UUID tenantId, CallerId callerId) {
        Conversation conversation = Conversation.start(tenantId, callerId);
        conversation.transitionTo(ConversationState.SLOT_FILLING);
        conversation.transitionTo(ConversationState.CONFIRMATION);
        return conversation;
    }

    /**
     * Creates a conversation in GOODBYE state.
     *
     * @param tenantId the tenant ID
     * @param callerId the caller's phone number
     * @return a conversation in goodbye state
     */
    public static Conversation goodbyeConversation(UUID tenantId, CallerId callerId) {
        Conversation conversation = Conversation.start(tenantId, callerId);
        conversation.transitionTo(ConversationState.GOODBYE);
        return conversation;
    }

    /**
     * Private constructor to prevent instantiation.
     */
    private ConversationTestFixtures() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }
}

