package com.worksphere.secretary.telephony.util.builders;

import com.worksphere.secretary.conversation.domain.model.CallerId;
import com.worksphere.secretary.conversation.domain.model.Conversation;
import com.worksphere.secretary.telephony.domain.model.Call;
import com.worksphere.secretary.telephony.domain.model.CallDirection;
import com.worksphere.secretary.telephony.domain.model.MediaStreamSession;
import com.worksphere.secretary.telephony.domain.model.TwilioCallSid;

import java.util.UUID;

/**
 * Builder for setting up complete call test scenarios.
 * <p>
 * Stage 10.2 - Phase 1: Test Utilities
 * <p>
 * Consolidates Call, MediaStreamSession, Conversation, and tenant setup
 * into a single fluent API. Replaces 20+ lines of boilerplate setup code
 * with a simple builder pattern.
 * <p>
 * Example usage:
 * <pre>{@code
 * CallSetup setup = CallSetupBuilder.inboundCall()
 *     .withTenant(tenantId)
 *     .withCallerId("+48123456789")
 *     .withStreamSid("MS-test-stream")
 *     .build();
 *
 * // Access components:
 * Call call = setup.getCall();
 * MediaStreamSession session = setup.getSession();
 * Conversation conversation = setup.getConversation();
 * }</pre>
 */
public class CallSetupBuilder {
    private UUID tenantId = UUID.randomUUID();
    private String callerPhoneNumber = "+48123456789";
    private String streamSid = "MS-test-stream-sid";
    private String twilioCallSid = "CA12345678901234567890123456789012";
    private CallDirection callDirection = CallDirection.INBOUND;
    private boolean answerCall = true;

    private CallSetupBuilder() {
    }

    /**
     * Creates a new builder for an inbound call.
     */
    public static CallSetupBuilder inboundCall() {
        return new CallSetupBuilder()
                .withCallDirection(CallDirection.INBOUND);
    }

    /**
     * Creates a new builder for an outbound call.
     */
    public static CallSetupBuilder outboundCall() {
        return new CallSetupBuilder()
                .withCallDirection(CallDirection.OUTBOUND);
    }

    /**
     * Sets the tenant ID.
     */
    public CallSetupBuilder withTenant(UUID tenantId) {
        this.tenantId = tenantId;
        return this;
    }

    /**
     * Sets the caller's phone number.
     */
    public CallSetupBuilder withCallerId(String phoneNumber) {
        this.callerPhoneNumber = phoneNumber;
        return this;
    }

    /**
     * Sets the media stream SID.
     */
    public CallSetupBuilder withStreamSid(String streamSid) {
        this.streamSid = streamSid;
        return this;
    }

    /**
     * Sets the Twilio call SID (must be 34 characters: "CA" + 32 alphanumeric).
     */
    public CallSetupBuilder withTwilioCallSid(String twilioCallSid) {
        if (twilioCallSid.length() != 34 || !twilioCallSid.startsWith("CA")) {
            throw new IllegalArgumentException(
                    "Twilio call SID must be 34 characters starting with 'CA'"
            );
        }
        this.twilioCallSid = twilioCallSid;
        return this;
    }

    /**
     * Sets the call direction.
     */
    public CallSetupBuilder withCallDirection(CallDirection direction) {
        this.callDirection = direction;
        return this;
    }

    /**
     * Sets whether the call should be answered (default: true).
     */
    public CallSetupBuilder withAnswered(boolean answered) {
        this.answerCall = answered;
        return this;
    }

    /**
     * Builds the complete call setup.
     *
     * @return CallSetup containing Call, MediaStreamSession, Conversation, and tenant ID
     */
    public CallSetup build() {
        // Create call
        Call call = Call.initiate(
                tenantId,
                TwilioCallSid.of(twilioCallSid),
                CallerId.of(callerPhoneNumber),
                null,
                callDirection
        );

        if (answerCall) {
            call.answer();
        }

        // Create media stream session
        MediaStreamSession session = MediaStreamSession.start(
                call.getId(),
                streamSid,
                twilioCallSid
        );

        // Create conversation
        Conversation conversation = Conversation.start(tenantId, CallerId.of(callerPhoneNumber));

        return new CallSetup(call, session, conversation, tenantId);
    }

    /**
     * Result object containing all components for a test call scenario.
     */
    public static class CallSetup {
        private final Call call;
        private final MediaStreamSession session;
        private final Conversation conversation;
        private final UUID tenantId;

        private CallSetup(Call call, MediaStreamSession session, Conversation conversation, UUID tenantId) {
            this.call = call;
            this.session = session;
            this.conversation = conversation;
            this.tenantId = tenantId;
        }

        public Call getCall() {
            return call;
        }

        public MediaStreamSession getSession() {
            return session;
        }

        public Conversation getConversation() {
            return conversation;
        }

        public UUID getTenantId() {
            return tenantId;
        }

        public UUID getCallId() {
            return call.getId();
        }

        public String getStreamSid() {
            return session.getStreamSid();
        }

        public UUID getConversationId() {
            return conversation.getId();
        }

        public String getCallerPhoneNumber() {
            return call.getCallerId().phoneNumber();
        }
    }
}
