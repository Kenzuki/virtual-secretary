package com.worksphere.secretary.telephony.domain.service.escalation;

import com.worksphere.secretary.conversation.domain.model.CallerId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.config.TwilioProperties;
import com.worksphere.secretary.telephony.domain.model.Call;
import com.worksphere.secretary.telephony.domain.model.CallDirection;
import com.worksphere.secretary.telephony.domain.model.TwilioCallSid;
import com.worksphere.secretary.telephony.infrastructure.twilio.TwilioCallManager;
import com.worksphere.secretary.telephony.repository.EscalationSessionRepository;
import com.worksphere.secretary.tenant.domain.EscalationPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransferToNumberStrategyTest {

    @Mock
    private TwilioCallManager callManager;

    @Mock
    private TwilioProperties twilioProperties;

    @Mock
    private EscalationSessionRepository sessionRepository;

    private TransferToNumberStrategy strategy;

    private static final String TWILIO_CALL_SID = "CA12345678901234567890123456789012";
    private static final UUID TENANT_ID = UUID.randomUUID();
    private static final String TRANSFER_NUMBER = "+1234567890";
    private static final String WEBHOOK_BASE_URL = "https://webhook.example.com";

    @BeforeEach
    void setUp() {
        strategy = new TransferToNumberStrategy(callManager, twilioProperties, sessionRepository);
    }

    @Test
    void shouldExecuteTransferSuccessfully() {
        // Given
        Call call = createTestCall();
        EscalationPolicy policy = EscalationPolicy.transferToNumber(TRANSFER_NUMBER);
        EscalationStrategy.EscalationContext context = new EscalationStrategy.EscalationContext(policy, Map.of());

        when(twilioProperties.webhookBaseUrl()).thenReturn(WEBHOOK_BASE_URL);
        when(callManager.isValidPhoneNumber(TRANSFER_NUMBER)).thenReturn(true);
        when(callManager.redirectCall(eq(TWILIO_CALL_SID), anyString())).thenReturn(Result.success(null));

        // When
        Result<Void> result = strategy.execute(call, context);

        // Then
        assertTrue(result.isSuccess());
        verify(callManager).isValidPhoneNumber(TRANSFER_NUMBER);
        verify(callManager).redirectCall(eq(TWILIO_CALL_SID), contains("/api/telephony/escalation/"));
        verify(sessionRepository, times(1)).save(any());
    }

    @Test
    void shouldFailWhenTransferNumberIsNull() {
        // Given
        Call call = createTestCall();
        EscalationPolicy policy = new EscalationPolicy(
                EscalationPolicy.Strategy.TRANSFER_TO_NUMBER,
                null, // null transfer number
                null,
                true
        );
        EscalationStrategy.EscalationContext context = new EscalationStrategy.EscalationContext(policy, Map.of());

        // When
        Result<Void> result = strategy.execute(call, context);

        // Then
        assertTrue(result.isFailure());
        assertTrue(result.getError().isPresent());
        assertTrue(result.getError().get().contains("not configured"));
        verify(callManager, never()).redirectCall(anyString(), anyString());
    }

    @Test
    void shouldFailWhenTransferNumberIsBlank() {
        // Given
        Call call = createTestCall();
        EscalationPolicy policy = new EscalationPolicy(
                EscalationPolicy.Strategy.TRANSFER_TO_NUMBER,
                "   ",
                null,
                true
        );
        EscalationStrategy.EscalationContext context = new EscalationStrategy.EscalationContext(policy, Map.of());

        // When
        Result<Void> result = strategy.execute(call, context);

        // Then
        assertTrue(result.isFailure());
        assertTrue(result.getError().get().contains("not configured"));
    }

    @Test
    void shouldFailWhenTransferNumberIsInvalid() {
        // Given
        Call call = createTestCall();
        String invalidNumber = "invalid-number";
        EscalationPolicy policy = EscalationPolicy.transferToNumber(invalidNumber);
        EscalationStrategy.EscalationContext context = new EscalationStrategy.EscalationContext(policy, Map.of());

        when(callManager.isValidPhoneNumber(invalidNumber)).thenReturn(false);

        // When
        Result<Void> result = strategy.execute(call, context);

        // Then
        assertTrue(result.isFailure());
        assertTrue(result.getError().get().contains("Invalid transfer number"));
        verify(callManager, never()).redirectCall(anyString(), anyString());
    }

    @Test
    void shouldFailAndSaveSessionWhenRedirectFails() {
        // Given
        Call call = createTestCall();
        EscalationPolicy policy = EscalationPolicy.transferToNumber(TRANSFER_NUMBER);
        EscalationStrategy.EscalationContext context = new EscalationStrategy.EscalationContext(policy, Map.of());

        when(twilioProperties.webhookBaseUrl()).thenReturn(WEBHOOK_BASE_URL);
        when(callManager.isValidPhoneNumber(TRANSFER_NUMBER)).thenReturn(true);
        when(callManager.redirectCall(eq(TWILIO_CALL_SID), anyString()))
                .thenReturn(Result.failure("Twilio API error"));

        // When
        Result<Void> result = strategy.execute(call, context);

        // Then
        assertTrue(result.isFailure());
        assertEquals("Twilio API error", result.getError().orElse(""));
        verify(sessionRepository, times(2)).save(any()); // Once for IN_PROGRESS, once for FAILED
    }

    @Test
    void shouldReturnCorrectStrategyType() {
        // When
        EscalationPolicy.Strategy type = strategy.getStrategyType();

        // Then
        assertEquals(EscalationPolicy.Strategy.TRANSFER_TO_NUMBER, type);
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
