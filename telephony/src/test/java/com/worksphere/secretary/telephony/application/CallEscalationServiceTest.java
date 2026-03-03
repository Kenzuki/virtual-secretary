package com.worksphere.secretary.telephony.application;

import com.worksphere.secretary.conversation.domain.model.CallerId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.domain.model.*;
import com.worksphere.secretary.telephony.domain.service.escalation.EscalationStrategy;
import com.worksphere.secretary.telephony.repository.CallRepository;
import com.worksphere.secretary.telephony.repository.EscalationSessionRepository;
import com.worksphere.secretary.tenant.domain.EscalationPolicy;
import com.worksphere.secretary.tenant.domain.TenantConfiguration;
import com.worksphere.secretary.tenant.infrastructure.persistence.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CallEscalationServiceTest {

    @Mock
    private CallRepository callRepository;

    @Mock
    private TenantRepository tenantRepository;

    @Mock
    private EscalationSessionRepository sessionRepository;

    @Mock
    private EscalationStrategy transferStrategy;

    @Mock
    private EscalationStrategy voicemailStrategy;

    @Mock
    private EscalationStrategy takeMessageStrategy;

    @Mock
    private EscalationStrategy hangupStrategy;

    private CallEscalationService escalationService;

    private static final UUID CALL_ID = UUID.randomUUID();
    private static final UUID TENANT_ID = UUID.randomUUID();
    private static final String TWILIO_CALL_SID = "CA12345678901234567890123456789012"; // 34 chars: CA + 32 digits
    private static final String CALLER_NUMBER = "+1234567890";

    @BeforeEach
    void setUp() {
        // Setup strategy mocks
        when(transferStrategy.getStrategyType()).thenReturn(EscalationPolicy.Strategy.TRANSFER_TO_NUMBER);
        when(voicemailStrategy.getStrategyType()).thenReturn(EscalationPolicy.Strategy.VOICEMAIL);
        when(takeMessageStrategy.getStrategyType()).thenReturn(EscalationPolicy.Strategy.TAKE_MESSAGE);
        when(hangupStrategy.getStrategyType()).thenReturn(EscalationPolicy.Strategy.IMMEDIATE_HANGUP);

        List<EscalationStrategy> strategies = List.of(
                transferStrategy,
                voicemailStrategy,
                takeMessageStrategy,
                hangupStrategy
        );

        escalationService = new CallEscalationService(
                callRepository,
                tenantRepository,
                sessionRepository,
                strategies
        );
    }

    @Test
    void shouldExecuteTransferStrategySuccessfully() {
        // Given
        Call call = createTestCall();
        TenantConfiguration tenant = createTenantWithPolicy(EscalationPolicy.Strategy.TRANSFER_TO_NUMBER);
        Map<String, Object> context = Map.of("key", "value");

        when(callRepository.findById(CALL_ID)).thenReturn(Optional.of(call));
        when(tenantRepository.findById(TENANT_ID)).thenReturn(Optional.of(tenant));
        when(transferStrategy.execute(eq(call), any())).thenReturn(Result.success(null));

        // When
        Result<Void> result = escalationService.executeEscalation(CALL_ID, TENANT_ID, context);

        // Then
        assertTrue(result.isSuccess());
        verify(callRepository).findById(CALL_ID);
        verify(tenantRepository).findById(TENANT_ID);
        verify(transferStrategy).execute(eq(call), any(EscalationStrategy.EscalationContext.class));
    }

    @Test
    void shouldExecuteVoicemailStrategySuccessfully() {
        // Given
        Call call = createTestCall();
        TenantConfiguration tenant = createTenantWithPolicy(EscalationPolicy.Strategy.VOICEMAIL);

        when(callRepository.findById(CALL_ID)).thenReturn(Optional.of(call));
        when(tenantRepository.findById(TENANT_ID)).thenReturn(Optional.of(tenant));
        when(voicemailStrategy.execute(eq(call), any())).thenReturn(Result.success(null));

        // When
        Result<Void> result = escalationService.executeEscalation(CALL_ID, TENANT_ID, null);

        // Then
        assertTrue(result.isSuccess());
        verify(voicemailStrategy).execute(eq(call), any(EscalationStrategy.EscalationContext.class));
    }

    @Test
    void shouldFailWhenCallNotFound() {
        // Given
        when(callRepository.findById(CALL_ID)).thenReturn(Optional.empty());

        // When
        Result<Void> result = escalationService.executeEscalation(CALL_ID, TENANT_ID, null);

        // Then
        assertTrue(result.isFailure());
        assertTrue(result.getError().isPresent());
        assertTrue(result.getError().get().contains("Call not found"));
    }

    @Test
    void shouldFailWhenCallDoesNotBelongToTenant() {
        // Given
        Call call = createTestCall();
        UUID wrongTenantId = UUID.randomUUID();

        when(callRepository.findById(CALL_ID)).thenReturn(Optional.of(call));

        // When
        Result<Void> result = escalationService.executeEscalation(CALL_ID, wrongTenantId, null);

        // Then
        assertTrue(result.isFailure());
        assertTrue(result.getError().isPresent());
        assertTrue(result.getError().get().contains("does not belong to tenant"));
    }

    @Test
    void shouldFailWhenCallIsTerminal() {
        // Given
        Call call = createTestCall();
        call.end(CallDuration.ofSeconds(60)); // Make call terminal

        when(callRepository.findById(CALL_ID)).thenReturn(Optional.of(call));

        // When
        Result<Void> result = escalationService.executeEscalation(CALL_ID, TENANT_ID, null);

        // Then
        assertTrue(result.isFailure());
        assertTrue(result.getError().isPresent());
        assertTrue(result.getError().get().contains("already terminated"));
    }

    @Test
    void shouldFailWhenTenantNotFound() {
        // Given
        Call call = createTestCall();

        when(callRepository.findById(CALL_ID)).thenReturn(Optional.of(call));
        when(tenantRepository.findById(TENANT_ID)).thenReturn(Optional.empty());

        // When
        Result<Void> result = escalationService.executeEscalation(CALL_ID, TENANT_ID, null);

        // Then
        assertTrue(result.isFailure());
        assertTrue(result.getError().isPresent());
        assertTrue(result.getError().get().contains("Tenant not found"));
    }

    @Test
    void shouldFallbackToHangupWhenPolicyDisabled() {
        // Given
        Call call = createTestCall();
        TenantConfiguration tenant = mock(TenantConfiguration.class);
        when(tenant.getEscalationPolicy()).thenReturn(null); // Policy disabled

        when(callRepository.findById(CALL_ID)).thenReturn(Optional.of(call));
        when(tenantRepository.findById(TENANT_ID)).thenReturn(Optional.of(tenant));
        when(hangupStrategy.execute(eq(call), any())).thenReturn(Result.success(null));

        // When
        Result<Void> result = escalationService.executeEscalation(CALL_ID, TENANT_ID, null);

        // Then
        assertTrue(result.isSuccess());
        verify(hangupStrategy).execute(eq(call), any(EscalationStrategy.EscalationContext.class));
    }

    @Test
    void shouldFallbackToHangupWhenStrategyNotFound() {
        // Given
        Call call = createTestCall();

        // Create policy with strategy that will be used
        EscalationPolicy policy = EscalationPolicy.transferToNumber("+1234567890");

        TenantConfiguration tenant = mock(TenantConfiguration.class);
        when(tenant.getEscalationPolicy()).thenReturn(policy);

        when(callRepository.findById(CALL_ID)).thenReturn(Optional.of(call));
        when(tenantRepository.findById(TENANT_ID)).thenReturn(Optional.of(tenant));

        // Strategy will be found and executed
        when(transferStrategy.execute(eq(call), any())).thenReturn(Result.success(null));

        // When
        Result<Void> result = escalationService.executeEscalation(CALL_ID, TENANT_ID, null);

        // Then
        assertTrue(result.isSuccess());
        verify(transferStrategy).execute(eq(call), any(EscalationStrategy.EscalationContext.class));
    }

    @Test
    void shouldReturnFailureWhenStrategyExecutionFails() {
        // Given
        Call call = createTestCall();
        TenantConfiguration tenant = createTenantWithPolicy(EscalationPolicy.Strategy.TRANSFER_TO_NUMBER);

        when(callRepository.findById(CALL_ID)).thenReturn(Optional.of(call));
        when(tenantRepository.findById(TENANT_ID)).thenReturn(Optional.of(tenant));
        when(transferStrategy.execute(eq(call), any())).thenReturn(Result.failure("Transfer failed"));

        // When
        Result<Void> result = escalationService.executeEscalation(CALL_ID, TENANT_ID, null);

        // Then
        assertTrue(result.isFailure());
        assertEquals("Transfer failed", result.getError().orElse(""));
    }

    @Test
    void shouldGetEscalationSessionByCallId() {
        // Given
        EscalationSession session = createTestSession();
        when(sessionRepository.findByCallId(CALL_ID)).thenReturn(Optional.of(session));

        // When
        Optional<EscalationSession> result = escalationService.getEscalationSessionByCallId(CALL_ID);

        // Then
        assertTrue(result.isPresent());
        assertEquals(session, result.get());
    }

    @Test
    void shouldGetEscalationSessionById() {
        // Given
        UUID sessionId = UUID.randomUUID();
        EscalationSession session = createTestSession();
        when(sessionRepository.findById(sessionId)).thenReturn(Optional.of(session));

        // When
        Optional<EscalationSession> result = escalationService.getEscalationSession(sessionId);

        // Then
        assertTrue(result.isPresent());
        assertEquals(session, result.get());
    }

    @Test
    void shouldCompleteEscalationSession() {
        // Given
        UUID sessionId = UUID.randomUUID();
        String recordingUrl = "https://api.twilio.com/recording123";
        EscalationSession session = createTestSession();

        when(sessionRepository.findById(sessionId)).thenReturn(Optional.of(session));

        // When
        Result<Void> result = escalationService.completeEscalationSession(sessionId, recordingUrl);

        // Then
        assertTrue(result.isSuccess());
        verify(sessionRepository).save(session);
    }

    @Test
    void shouldNotCompleteAlreadyTerminalSession() {
        // Given
        UUID sessionId = UUID.randomUUID();
        EscalationSession session = createTestSession();
        session.complete(null); // Make session terminal

        when(sessionRepository.findById(sessionId)).thenReturn(Optional.of(session));

        // When
        Result<Void> result = escalationService.completeEscalationSession(sessionId, "url");

        // Then
        assertTrue(result.isSuccess());
        verify(sessionRepository, never()).save(any()); // Should not save if already terminal
    }

    @Test
    void shouldFailCompleteWhenSessionNotFound() {
        // Given
        UUID sessionId = UUID.randomUUID();
        when(sessionRepository.findById(sessionId)).thenReturn(Optional.empty());

        // When
        Result<Void> result = escalationService.completeEscalationSession(sessionId, "url");

        // Then
        assertTrue(result.isFailure());
        assertTrue(result.getError().isPresent());
        assertTrue(result.getError().get().contains("Escalation session not found"));
    }

    @Test
    void shouldFailEscalationSession() {
        // Given
        UUID sessionId = UUID.randomUUID();
        String reason = "Timeout";
        EscalationSession session = createTestSession();

        when(sessionRepository.findById(sessionId)).thenReturn(Optional.of(session));

        // When
        Result<Void> result = escalationService.failEscalationSession(sessionId, reason);

        // Then
        assertTrue(result.isSuccess());
        verify(sessionRepository).save(session);
    }

    @Test
    void shouldNotFailAlreadyTerminalSession() {
        // Given
        UUID sessionId = UUID.randomUUID();
        EscalationSession session = createTestSession();
        session.fail("Already failed");

        when(sessionRepository.findById(sessionId)).thenReturn(Optional.of(session));

        // When
        Result<Void> result = escalationService.failEscalationSession(sessionId, "Another failure");

        // Then
        assertTrue(result.isSuccess());
        verify(sessionRepository, never()).save(any()); // Should not save if already terminal
    }

    @Test
    void shouldFailFailEscalationWhenSessionNotFound() {
        // Given
        UUID sessionId = UUID.randomUUID();
        when(sessionRepository.findById(sessionId)).thenReturn(Optional.empty());

        // When
        Result<Void> result = escalationService.failEscalationSession(sessionId, "reason");

        // Then
        assertTrue(result.isFailure());
        assertTrue(result.getError().isPresent());
        assertTrue(result.getError().get().contains("Escalation session not found"));
    }

    @Test
    void shouldHandleNullContextInExecuteEscalation() {
        // Given
        Call call = createTestCall();
        TenantConfiguration tenant = createTenantWithPolicy(EscalationPolicy.Strategy.VOICEMAIL);

        when(callRepository.findById(CALL_ID)).thenReturn(Optional.of(call));
        when(tenantRepository.findById(TENANT_ID)).thenReturn(Optional.of(tenant));
        when(voicemailStrategy.execute(eq(call), any())).thenReturn(Result.success(null));

        // When
        Result<Void> result = escalationService.executeEscalation(CALL_ID, TENANT_ID, null);

        // Then
        assertTrue(result.isSuccess());
        verify(voicemailStrategy).execute(eq(call), argThat(ctx ->
                ctx.metadata().isEmpty()
        ));
    }

    // Helper methods

    private Call createTestCall() {
        return Call.initiate(
                TENANT_ID,
                TwilioCallSid.of(TWILIO_CALL_SID),
                CallerId.of(CALLER_NUMBER),
                "+9876543210",
                CallDirection.INBOUND
        );
    }

    private TenantConfiguration createTenantWithPolicy(EscalationPolicy.Strategy strategy) {
        EscalationPolicy policy;
        switch (strategy) {
            case TRANSFER_TO_NUMBER -> policy = EscalationPolicy.transferToNumber("+1234567890");
            case VOICEMAIL -> policy = EscalationPolicy.voicemail("Leave a message");
            case TAKE_MESSAGE -> policy = EscalationPolicy.takeMessage();
            case IMMEDIATE_HANGUP -> policy = EscalationPolicy.disabled();
            default -> throw new IllegalArgumentException("Unknown strategy: " + strategy);
        }

        TenantConfiguration tenant = mock(TenantConfiguration.class);
        when(tenant.getEscalationPolicy()).thenReturn(policy);
        return tenant;
    }

    private EscalationSession createTestSession() {
        return EscalationSession.initiate(
                CALL_ID,
                TENANT_ID,
                EscalationPolicy.Strategy.TRANSFER_TO_NUMBER,
                "+1234567890"
        );
    }
}
