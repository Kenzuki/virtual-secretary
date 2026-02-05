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
class VoicemailStrategyTest {

    @Mock
    private TwilioCallManager callManager;

    @Mock
    private TwilioProperties twilioProperties;

    @Mock
    private EscalationSessionRepository sessionRepository;

    private VoicemailStrategy strategy;

    private static final String TWILIO_CALL_SID = "CA12345678901234567890123456789012";
    private static final UUID TENANT_ID = UUID.randomUUID();
    private static final String WEBHOOK_BASE_URL = "https://webhook.example.com";

    @BeforeEach
    void setUp() {
        strategy = new VoicemailStrategy(callManager, twilioProperties, sessionRepository);
    }

    @Test
    void shouldExecuteVoicemailSuccessfully() {
        // Given
        Call call = createTestCall();
        EscalationPolicy policy = EscalationPolicy.voicemail("Please leave a message");
        EscalationStrategy.EscalationContext context = new EscalationStrategy.EscalationContext(policy, Map.of());

        when(twilioProperties.webhookBaseUrl()).thenReturn(WEBHOOK_BASE_URL);
        when(callManager.redirectCall(eq(TWILIO_CALL_SID), anyString())).thenReturn(Result.success(null));

        // When
        Result<Void> result = strategy.execute(call, context);

        // Then
        assertTrue(result.isSuccess());
        verify(callManager).redirectCall(eq(TWILIO_CALL_SID), contains("/voicemail"));
        verify(sessionRepository, times(1)).save(any());
    }

    @Test
    void shouldFailAndSaveSessionWhenRedirectFails() {
        // Given
        Call call = createTestCall();
        EscalationPolicy policy = EscalationPolicy.voicemail("Leave a message");
        EscalationStrategy.EscalationContext context = new EscalationStrategy.EscalationContext(policy, Map.of());

        when(twilioProperties.webhookBaseUrl()).thenReturn(WEBHOOK_BASE_URL);
        when(callManager.redirectCall(eq(TWILIO_CALL_SID), anyString()))
                .thenReturn(Result.failure("Redirect failed"));

        // When
        Result<Void> result = strategy.execute(call, context);

        // Then
        assertTrue(result.isFailure());
        assertEquals("Redirect failed", result.getError().orElse(""));
        verify(sessionRepository, times(2)).save(any()); // IN_PROGRESS + FAILED
    }

    @Test
    void shouldReturnCorrectStrategyType() {
        // When
        EscalationPolicy.Strategy type = strategy.getStrategyType();

        // Then
        assertEquals(EscalationPolicy.Strategy.VOICEMAIL, type);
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
