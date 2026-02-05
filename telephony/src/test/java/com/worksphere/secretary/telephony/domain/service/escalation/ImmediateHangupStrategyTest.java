package com.worksphere.secretary.telephony.domain.service.escalation;

import com.worksphere.secretary.conversation.domain.model.CallerId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.domain.model.Call;
import com.worksphere.secretary.telephony.domain.model.CallDirection;
import com.worksphere.secretary.telephony.domain.model.TwilioCallSid;
import com.worksphere.secretary.telephony.infrastructure.twilio.TwilioCallManager;
import com.worksphere.secretary.tenant.domain.EscalationPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ImmediateHangupStrategyTest {

    @Mock
    private TwilioCallManager callManager;

    private ImmediateHangupStrategy strategy;

    private static final String TWILIO_CALL_SID = "CA12345678901234567890123456789012";
    private static final UUID TENANT_ID = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        strategy = new ImmediateHangupStrategy(callManager);
    }

    @Test
    void shouldHangupCallSuccessfully() {
        // Given
        Call call = createTestCall();
        EscalationPolicy policy = EscalationPolicy.disabled();
        EscalationStrategy.EscalationContext context = new EscalationStrategy.EscalationContext(policy, Map.of());

        when(callManager.hangupCall(TWILIO_CALL_SID)).thenReturn(Result.success(null));

        // When
        Result<Void> result = strategy.execute(call, context);

        // Then
        assertTrue(result.isSuccess());
        verify(callManager).hangupCall(TWILIO_CALL_SID);
    }

    @Test
    void shouldFailWhenHangupFails() {
        // Given
        Call call = createTestCall();
        EscalationPolicy policy = EscalationPolicy.disabled();
        EscalationStrategy.EscalationContext context = new EscalationStrategy.EscalationContext(policy, Map.of());

        when(callManager.hangupCall(TWILIO_CALL_SID)).thenReturn(Result.failure("Hangup failed"));

        // When
        Result<Void> result = strategy.execute(call, context);

        // Then
        assertTrue(result.isFailure());
        assertEquals("Hangup failed", result.getError().orElse(""));
    }

    @Test
    void shouldReturnCorrectStrategyType() {
        // When
        EscalationPolicy.Strategy type = strategy.getStrategyType();

        // Then
        assertEquals(EscalationPolicy.Strategy.IMMEDIATE_HANGUP, type);
    }

    private Call createTestCall() {
        return Call.initiate(
                TENANT_ID,
                TwilioCallSid.of(TWILIO_CALL_SID),
                new CallerId("+9876543210"),
                "+1234567890",
                CallDirection.INBOUND
        );
    }
}
