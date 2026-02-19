package com.worksphere.secretary.telephony.domain.model;

import com.worksphere.secretary.conversation.domain.model.CallerId;
import com.worksphere.secretary.domain.core.Result;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class CallTest {

    @Test
    void shouldInitiateInboundCall() {
        // Given
        UUID tenantId = UUID.randomUUID();
        TwilioCallSid twilioSid = TwilioCallSid.of("CA12345678901234567890123456789012");
        CallerId callerId = CallerId.of("+48123456789");

        // When
        Call call = Call.initiate(tenantId, twilioSid, callerId, null, CallDirection.INBOUND);

        // Then
        assertThat(call).isNotNull();
        assertThat(call.getStatus()).isEqualTo(CallStatus.INITIATED);
        assertThat(call.isActive()).isTrue();
        assertThat(call.isTerminal()).isFalse();
        assertThat(call.getDomainEvents()).hasSize(1);
        assertThat(call.getDirection()).isEqualTo(CallDirection.INBOUND);
        assertThat(call.getCallerId()).isEqualTo(callerId);
        assertThat(call.getTwilioCallSid()).isEqualTo(twilioSid);
    }

    @Test
    void shouldInitiateOutboundCall() {
        // Given
        UUID tenantId = UUID.randomUUID();
        TwilioCallSid twilioSid = TwilioCallSid.of("CA12345678901234567890123456789012");
        CallerId callerId = CallerId.of("+48123456789");
        String recipientNumber = "+48987654321";

        // When
        Call call = Call.initiate(tenantId, twilioSid, callerId, recipientNumber, CallDirection.OUTBOUND);

        // Then
        assertThat(call).isNotNull();
        assertThat(call.getDirection()).isEqualTo(CallDirection.OUTBOUND);
        assertThat(call.getRecipientNumber()).isEqualTo(recipientNumber);
    }

    @Test
    void shouldTransitionToInProgress() {
        // Given
        Call call = createInitiatedCall();

        // When
        Result<Call> result = call.answer();

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(call.getStatus()).isEqualTo(CallStatus.IN_PROGRESS);
        assertThat(call.getAnsweredAt()).isNotNull();
        assertThat(call.isActive()).isTrue();
        assertThat(call.getDomainEvents()).hasSize(2); // CallInitiated + CallAnswered
    }

    @Test
    void shouldCompleteCall() {
        // Given
        Call call = createAnsweredCall();
        CallDuration duration = CallDuration.ofSeconds(120);

        // When
        Result<Call> result = call.end(duration);

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(call.getStatus()).isEqualTo(CallStatus.COMPLETED);
        assertThat(call.getDuration()).isEqualTo(120);
        assertThat(call.getEndedAt()).isNotNull();
        assertThat(call.isTerminal()).isTrue();
        assertThat(call.isActive()).isFalse();
        assertThat(call.getDomainEvents()).hasSize(3); // CallInitiated + CallAnswered + CallEnded
    }

    @Test
    void shouldNotAnswerAlreadyCompletedCall() {
        // Given
        Call call = createCompletedCall();

        // When
        Result<Call> result = call.answer();

        // Then
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent()
                .get().asString().contains("Cannot answer");
    }

    @Test
    void shouldNotEndAlreadyCompletedCall() {
        // Given
        Call call = createCompletedCall();

        // When
        Result<Call> result = call.end(CallDuration.ofSeconds(60));

        // Then
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent()
                .get().asString().contains("terminal state");
    }

    @Test
    void shouldFailCallWithReason() {
        // Given
        Call call = createInitiatedCall();

        // When
        Result<Call> result = call.fail("Network error");

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(call.getStatus()).isEqualTo(CallStatus.FAILED);
        assertThat(call.getEndedAt()).isNotNull();
        assertThat(call.isTerminal()).isTrue();
        assertThat(call.getDomainEvents()).hasSize(2); // CallInitiated + CallFailed
    }

    @Test
    void shouldMarkAsNoAnswerWhenReasonContainsNoAnswer() {
        // Given
        Call call = createInitiatedCall();

        // When
        Result<Call> result = call.fail("No answer from recipient");

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(call.getStatus()).isEqualTo(CallStatus.NO_ANSWER);
        assertThat(call.isTerminal()).isTrue();
    }

    @Test
    void shouldAttachRecording() {
        // Given
        Call call = createCompletedCall();
        String recordingUrl = "https://api.twilio.com/recordings/RE123";
        int durationSeconds = 120;

        // When
        call.attachRecording(recordingUrl, durationSeconds, null);

        // Then
        assertThat(call.hasRecording()).isTrue();
        assertThat(call.getRecordingUrl()).isEqualTo(recordingUrl);
        assertThat(call.getRecordingDuration()).isEqualTo(durationSeconds);
    }

    @Test
    void shouldNotAttachRecordingWithNegativeDuration() {
        // Given
        Call call = createCompletedCall();

        // When/Then
        assertThatThrownBy(() -> call.attachRecording("https://api.twilio.com/recordings/RE123", -10, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("negative");
    }

    @Test
    void shouldNotAttachRecordingWithNullUrl() {
        // Given
        Call call = createCompletedCall();

        // When/Then
        assertThatThrownBy(() -> call.attachRecording(null, 120, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void shouldClearRecording() {
        // Given
        Call call = createCallWithRecording();
        assertThat(call.hasRecording()).isTrue();

        // When
        call.clearRecording();

        // Then
        assertThat(call.hasRecording()).isFalse();
        assertThat(call.getRecordingUrl()).isNull();
        assertThat(call.getRecordingDuration()).isNull();
    }

    @Test
    void shouldLinkConversation() {
        // Given
        Call call = createInitiatedCall();
        UUID conversationId = UUID.randomUUID();

        // When
        call.linkConversation(conversationId);

        // Then
        assertThat(call.isLinkedToConversation()).isTrue();
        assertThat(call.getConversationId()).isEqualTo(conversationId);
    }

    @Test
    void shouldNotLinkConversationTwice() {
        // Given
        Call call = createInitiatedCall();
        UUID conversationId = UUID.randomUUID();
        call.linkConversation(conversationId);

        // When/Then
        assertThatThrownBy(() -> call.linkConversation(UUID.randomUUID()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already linked");
    }

    @Test
    void shouldNotLinkNullConversation() {
        // Given
        Call call = createInitiatedCall();

        // When/Then
        assertThatThrownBy(() -> call.linkConversation(null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void shouldIdentifyActiveStatuses() {
        // Given/When/Then
        assertThat(createInitiatedCall().isActive()).isTrue();
        assertThat(createAnsweredCall().isActive()).isTrue();
        assertThat(createCompletedCall().isActive()).isFalse();
        assertThat(createFailedCall().isActive()).isFalse();
    }

    @Test
    void shouldIdentifyTerminalStatuses() {
        // Given/When/Then
        assertThat(createInitiatedCall().isTerminal()).isFalse();
        assertThat(createAnsweredCall().isTerminal()).isFalse();
        assertThat(createCompletedCall().isTerminal()).isTrue();
        assertThat(createFailedCall().isTerminal()).isTrue();
    }

    // Helper methods

    private Call createInitiatedCall() {
        return Call.initiate(
                UUID.randomUUID(),
                TwilioCallSid.of("CA12345678901234567890123456789012"),
                CallerId.of("+48123456789"),
                null,
                CallDirection.INBOUND
        );
    }

    private Call createAnsweredCall() {
        Call call = createInitiatedCall();
        call.answer();
        return call;
    }

    private Call createCompletedCall() {
        Call call = createAnsweredCall();
        call.end(CallDuration.ofSeconds(120));
        return call;
    }

    private Call createFailedCall() {
        Call call = createInitiatedCall();
        call.fail("Network error");
        return call;
    }

    private Call createCallWithRecording() {
        Call call = createCompletedCall();
        call.attachRecording("https://api.twilio.com/recordings/RE123", 120, null);
        return call;
    }
}
