package com.worksphere.secretary.telephony.integration;

import com.worksphere.secretary.conversation.domain.model.CallerId;
import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.application.CallEscalationService;
import com.worksphere.secretary.telephony.config.TwilioProperties;
import com.worksphere.secretary.telephony.domain.model.*;
import com.worksphere.secretary.telephony.domain.service.escalation.*;
import com.worksphere.secretary.telephony.infrastructure.twilio.TwilioCallManager;
import com.worksphere.secretary.telephony.repository.CallRepository;
import com.worksphere.secretary.telephony.repository.EscalationSessionRepository;
import com.worksphere.secretary.tenant.domain.EscalationPolicy;
import com.worksphere.secretary.tenant.domain.TenantConfiguration;
import com.worksphere.secretary.tenant.infrastructure.persistence.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

/**
 * Integration test for end-to-end escalation flow.
 * <p>
 * Tests the full escalation flow from executeEscalation() through strategy execution
 * to session persistence and completion.
 * <p>
 * Uses mock repositories and Twilio SDK to focus on business logic integration.
 */
class EscalationFlowIntegrationTest {

    private CallRepository callRepository;
    private EscalationSessionRepository sessionRepository;
    private TenantRepository tenantRepository;

    private TwilioCallManager mockCallManager;
    private CallEscalationService escalationService;

    private UUID tenantId;
    private TenantConfiguration tenant;
    private Map<UUID, Call> callStore;
    private Map<UUID, EscalationSession> sessionStore;

    @BeforeEach
    void setUp() {
        // Initialize data stores
        callStore = new HashMap<>();
        sessionStore = new HashMap<>();

        // Mock repositories
        callRepository = mock(CallRepository.class);
        sessionRepository = mock(EscalationSessionRepository.class);
        tenantRepository = mock(TenantRepository.class);

        // Configure repository behavior
        setupRepositoryMocks();

        // Mock external dependencies
        mockCallManager = mock(TwilioCallManager.class);
        TwilioProperties twilioProperties = new TwilioProperties(
                "test-account-sid",
                "test-auth-token",
                "+15551234567",
                "https://test-webhook.example.com",
                false, // signature validation disabled for tests
                null, // use default recording config
                null  // use default media streaming config
        );

        // Setup tenant
        tenantId = UUID.randomUUID();
        tenant = new TenantConfiguration(TenantId.of(tenantId), "Test Company");
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));
        when(tenantRepository.save(any(TenantConfiguration.class))).thenAnswer(inv -> inv.getArgument(0));

        // Create strategies
        TransferToNumberStrategy transferStrategy = new TransferToNumberStrategy(
                mockCallManager,
                twilioProperties,
                sessionRepository
        );
        VoicemailStrategy voicemailStrategy = new VoicemailStrategy(
                mockCallManager,
                twilioProperties,
                sessionRepository
        );
        TakeMessageStrategy takeMessageStrategy = new TakeMessageStrategy(
                mockCallManager,
                twilioProperties,
                sessionRepository
        );
        ImmediateHangupStrategy hangupStrategy = new ImmediateHangupStrategy(
                mockCallManager
        );

        List<EscalationStrategy> strategies = List.of(
                transferStrategy,
                voicemailStrategy,
                takeMessageStrategy,
                hangupStrategy
        );

        // Create service
        escalationService = new CallEscalationService(
                callRepository,
                tenantRepository,
                sessionRepository,
                strategies
        );
    }

    private void setupRepositoryMocks() {
        // CallRepository mocks
        when(callRepository.findById(any(UUID.class))).thenAnswer(inv ->
                Optional.ofNullable(callStore.get((UUID) inv.getArgument(0)))
        );
        when(callRepository.save(any(Call.class))).thenAnswer(inv -> {
            Call call = inv.getArgument(0);
            callStore.put(call.getId(), call);
            return call;
        });
        when(callRepository.saveAll(any())).thenAnswer(inv -> {
            List<Call> calls = inv.getArgument(0);
            calls.forEach(c -> callStore.put(c.getId(), c));
            return calls;
        });

        // EscalationSessionRepository mocks
        when(sessionRepository.findById(any(UUID.class))).thenAnswer(inv ->
                Optional.ofNullable(sessionStore.get((UUID) inv.getArgument(0)))
        );
        when(sessionRepository.save(any(EscalationSession.class))).thenAnswer(inv -> {
            EscalationSession session = inv.getArgument(0);
            sessionStore.put(session.getId(), session);
            return session;
        });
        when(sessionRepository.findByCallId(any(UUID.class))).thenAnswer(inv -> {
            UUID callId = inv.getArgument(0);
            return sessionStore.values().stream()
                    .filter(s -> s.getCallId().equals(callId))
                    .findFirst();
        });
        when(sessionRepository.findByTenantIdOrderByCreatedAtDesc(any(UUID.class))).thenAnswer(inv -> {
            UUID tenantId = inv.getArgument(0);
            return sessionStore.values().stream()
                    .filter(s -> s.getTenantId().equals(tenantId))
                    .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                    .toList();
        });
    }

    @Test
    @DisplayName("Full escalation flow: transfer to number strategy with session persistence")
    void shouldExecuteTransferToNumberFlowSuccessfully() {
        // Given: Call exists and tenant has transfer policy
        Call call = createTestCall(tenantId, CallStatus.IN_PROGRESS);
        callRepository.save(call);

        EscalationPolicy policy = EscalationPolicy.transferToNumber("+15559876543");
        tenant.setEscalationPolicy(policy);
        tenantRepository.save(tenant);

        // Mock Twilio redirect success
        when(mockCallManager.isValidPhoneNumber(any())).thenReturn(true);
        when(mockCallManager.redirectCall(any(), any())).thenReturn(Result.success(null));

        // When: Execute escalation
        Result<Void> result = escalationService.executeEscalation(
                call.getId(),
                tenantId,
                Map.of("reason", "user requested agent")
        );

        // Then: Escalation succeeds
        assertThat(result.isSuccess()).isTrue();

        // Verify session was created and persisted
        List<EscalationSession> sessions = sessionRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
        assertThat(sessions).hasSize(1);

        EscalationSession session = sessions.getFirst();
        assertThat(session.getCallId()).isEqualTo(call.getId());
        assertThat(session.getTenantId()).isEqualTo(tenantId);
        assertThat(session.getStrategy()).isEqualTo(EscalationPolicy.Strategy.TRANSFER_TO_NUMBER);
        assertThat(session.getStatus()).isEqualTo(EscalationSession.Status.IN_PROGRESS);
        assertThat(session.getTargetNumber()).isEqualTo("+15559876543");
    }

    @Test
    @DisplayName("Escalation flow: voicemail strategy creates session with correct strategy")
    void shouldExecuteVoicemailFlowSuccessfully() {
        // Given: Call exists and tenant has voicemail policy
        Call call = createTestCall(tenantId, CallStatus.IN_PROGRESS);
        callRepository.save(call);

        EscalationPolicy policy = EscalationPolicy.voicemail("Please leave a message after the beep.");
        tenant.setEscalationPolicy(policy);
        tenantRepository.save(tenant);

        // Mock Twilio redirect success
        when(mockCallManager.redirectCall(any(), any())).thenReturn(Result.success(null));

        // When: Execute escalation
        Result<Void> result = escalationService.executeEscalation(
                call.getId(),
                tenantId,
                Map.of()
        );

        // Then: Escalation succeeds
        assertThat(result.isSuccess()).isTrue();

        // Verify session strategy is VOICEMAIL
        List<EscalationSession> sessions = sessionRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
        assertThat(sessions).hasSize(1);
        assertThat(sessions.getFirst().getStrategy()).isEqualTo(EscalationPolicy.Strategy.VOICEMAIL);
        assertThat(sessions.getFirst().getStatus()).isEqualTo(EscalationSession.Status.IN_PROGRESS);
    }

    @Test
    @DisplayName("Escalation flow: take message strategy")
    void shouldExecuteTakeMessageFlowSuccessfully() {
        // Given: Call exists and tenant has take message policy
        Call call = createTestCall(tenantId, CallStatus.IN_PROGRESS);
        callRepository.save(call);

        EscalationPolicy policy = EscalationPolicy.takeMessage();
        tenant.setEscalationPolicy(policy);
        tenantRepository.save(tenant);

        // Mock Twilio redirect success
        when(mockCallManager.redirectCall(any(), any())).thenReturn(Result.success(null));

        // When: Execute escalation
        Result<Void> result = escalationService.executeEscalation(
                call.getId(),
                tenantId,
                Map.of()
        );

        // Then: Escalation succeeds
        assertThat(result.isSuccess()).isTrue();

        // Verify session strategy is TAKE_MESSAGE
        List<EscalationSession> sessions = sessionRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
        assertThat(sessions).hasSize(1);
        assertThat(sessions.getFirst().getStrategy()).isEqualTo(EscalationPolicy.Strategy.TAKE_MESSAGE);
    }

    @Test
    @DisplayName("Escalation flow: immediate hangup strategy")
    void shouldExecuteImmediateHangupFlowSuccessfully() {
        // Given: Call exists and tenant has disabled escalation
        Call call = createTestCall(tenantId, CallStatus.IN_PROGRESS);
        callRepository.save(call);

        // No escalation policy (or disabled)
        tenant.setEscalationPolicy(null);
        tenantRepository.save(tenant);

        // Mock Twilio hangup success
        when(mockCallManager.hangupCall(any())).thenReturn(Result.success(null));

        // When: Execute escalation
        Result<Void> result = escalationService.executeEscalation(
                call.getId(),
                tenantId,
                Map.of()
        );

        // Then: Escalation succeeds with hangup
        assertThat(result.isSuccess()).isTrue();

        // Note: ImmediateHangupStrategy does not create a session (by design)
        // It just hangs up the call immediately without tracking
        List<EscalationSession> sessions = sessionRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
        assertThat(sessions).isEmpty();
    }

    @Test
    @DisplayName("Escalation fails when call not found")
    void shouldFailEscalationWhenCallNotFound() {
        // Given: Call does not exist
        UUID nonExistentCallId = UUID.randomUUID();

        // When: Execute escalation returns failure
        Result<Void> result = escalationService.executeEscalation(nonExistentCallId, tenantId, Map.of());

        // Then
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent().get().asString().contains("Call not found");

        // No session created
        List<EscalationSession> sessions = sessionRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
        assertThat(sessions).isEmpty();
    }

    @Test
    @DisplayName("Escalation fails when call belongs to different tenant")
    void shouldFailEscalationWhenCallBelongsToDifferentTenant() {
        // Given: Call belongs to different tenant
        UUID otherTenantId = UUID.randomUUID();
        TenantConfiguration otherTenant = new TenantConfiguration(TenantId.of(otherTenantId), "Other Company");
        when(tenantRepository.findById(otherTenantId)).thenReturn(Optional.of(otherTenant));

        Call call = createTestCall(otherTenantId, CallStatus.IN_PROGRESS);
        callRepository.save(call);

        // When: Execute escalation with wrong tenant
        Result<Void> result = escalationService.executeEscalation(
                call.getId(),
                tenantId,
                Map.of()
        );

        // Then: Escalation fails
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError().orElse("")).contains("does not belong to tenant");
    }

    @Test
    @DisplayName("Escalation fails when call is already terminated")
    void shouldFailEscalationWhenCallIsAlreadyTerminated() {
        // Given: Call is already completed
        Call call = createTestCall(tenantId, CallStatus.COMPLETED);
        callRepository.save(call);

        // When: Execute escalation
        Result<Void> result = escalationService.executeEscalation(
                call.getId(),
                tenantId,
                Map.of()
        );

        // Then: Escalation fails
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError().orElse("")).contains("already terminated");
    }

    @Test
    @DisplayName("Escalation creates failed session when Twilio redirect fails")
    void shouldCreateFailedSessionWhenTwilioRedirectFails() {
        // Given: Call exists and tenant has transfer policy
        Call call = createTestCall(tenantId, CallStatus.IN_PROGRESS);
        callRepository.save(call);

        EscalationPolicy policy = EscalationPolicy.transferToNumber("+15559876543");
        tenant.setEscalationPolicy(policy);
        tenantRepository.save(tenant);

        // Mock Twilio redirect failure
        when(mockCallManager.isValidPhoneNumber(any())).thenReturn(true);
        when(mockCallManager.redirectCall(any(), any()))
                .thenReturn(Result.failure("Twilio API error"));

        // When: Execute escalation
        Result<Void> result = escalationService.executeEscalation(
                call.getId(),
                tenantId,
                Map.of()
        );

        // Then: Escalation fails
        assertThat(result.isFailure()).isTrue();

        // Verify session was created and marked as failed
        List<EscalationSession> sessions = sessionRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
        assertThat(sessions).hasSize(1);
        assertThat(sessions.getFirst().getStatus()).isEqualTo(EscalationSession.Status.FAILED);
        assertThat(sessions.getFirst().getFailureReason()).isNotNull();
    }

    @Test
    @DisplayName("Complete escalation session with recording URL")
    void shouldCompleteEscalationSessionWithRecordingUrl() {
        // Given: Escalation session exists
        Call call = createTestCall(tenantId, CallStatus.IN_PROGRESS);
        callRepository.save(call);

        EscalationSession session = EscalationSession.initiate(
                call.getId(),
                tenantId,
                EscalationPolicy.Strategy.VOICEMAIL,
                null
        );
        session.markInProgress();
        sessionRepository.save(session);

        // When: Complete session with recording
        Result<Void> result = escalationService.completeEscalationSession(
                session.getId(),
                "https://api.twilio.com/recordings/RE123"
        );

        // Then: Session is completed
        assertThat(result.isSuccess()).isTrue();

        EscalationSession updated = sessionRepository.findById(session.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(EscalationSession.Status.COMPLETED);
        assertThat(updated.getRecordingUrl()).isEqualTo("https://api.twilio.com/recordings/RE123");
        assertThat(updated.getCompletedAt()).isNotNull();
    }

    @Test
    @DisplayName("Fail escalation session with reason")
    void shouldFailEscalationSessionWithReason() {
        // Given: Escalation session exists
        Call call = createTestCall(tenantId, CallStatus.IN_PROGRESS);
        callRepository.save(call);

        EscalationSession session = EscalationSession.initiate(
                call.getId(),
                tenantId,
                EscalationPolicy.Strategy.TRANSFER_TO_NUMBER,
                "+15559876543"
        );
        session.markInProgress();
        sessionRepository.save(session);

        // When: Fail session
        Result<Void> result = escalationService.failEscalationSession(
                session.getId(),
                "Dial failed with status: no-answer"
        );

        // Then: Session is failed
        assertThat(result.isSuccess()).isTrue();

        EscalationSession updated = sessionRepository.findById(session.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(EscalationSession.Status.FAILED);
        assertThat(updated.getFailureReason()).isEqualTo("Dial failed with status: no-answer");
        assertThat(updated.getCompletedAt()).isNotNull();
    }

    @Test
    @DisplayName("Get escalation session by call ID")
    void shouldGetEscalationSessionByCallId() {
        // Given: Escalation session exists for a call
        Call call = createTestCall(tenantId, CallStatus.IN_PROGRESS);
        callRepository.save(call);

        EscalationSession session = EscalationSession.initiate(
                call.getId(),
                tenantId,
                EscalationPolicy.Strategy.VOICEMAIL,
                null
        );
        sessionRepository.save(session);

        // When: Get session by call ID
        var result = escalationService.getEscalationSessionByCallId(call.getId());

        // Then: Session is found
        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(session.getId());
        assertThat(result.get().getCallId()).isEqualTo(call.getId());
    }

    @Test
    @DisplayName("Multiple escalations for different calls are tracked separately")
    void shouldTrackMultipleEscalationsForDifferentCallsSeparately() {
        // Given: Multiple calls
        Call call1 = createTestCall(tenantId, CallStatus.IN_PROGRESS);
        Call call2 = createTestCall(tenantId, CallStatus.IN_PROGRESS);
        callRepository.saveAll(List.of(call1, call2));

        EscalationPolicy policy = EscalationPolicy.voicemail("Leave a message");
        tenant.setEscalationPolicy(policy);
        tenantRepository.save(tenant);

        when(mockCallManager.redirectCall(any(), any())).thenReturn(Result.success(null));

        // When: Execute escalation for both calls
        escalationService.executeEscalation(call1.getId(), tenantId, Map.of());
        escalationService.executeEscalation(call2.getId(), tenantId, Map.of());

        // Then: Both sessions are tracked
        List<EscalationSession> sessions = sessionRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
        assertThat(sessions).hasSize(2);
        assertThat(sessions).extracting(EscalationSession::getCallId)
                .containsExactlyInAnyOrder(call1.getId(), call2.getId());
    }

    // Helper methods

    private Call createTestCall(UUID tenantId, CallStatus status) {
        String callSid = "CA" + UUID.randomUUID().toString().replace("-", "").substring(0, 32);
        Call call = Call.initiate(
                tenantId,
                TwilioCallSid.of(callSid),
                CallerId.of("+15551234567"),
                null, // recipient number (null for inbound)
                CallDirection.INBOUND
        );

        // Set status based on requirement
        if (status == CallStatus.IN_PROGRESS) {
            call.answer();
        } else if (status == CallStatus.COMPLETED) {
            call.answer();
            call.end(CallDuration.ofSeconds(60));
        } else if (status == CallStatus.FAILED) {
            call.fail("test-failure");
        }

        return call;
    }
}
