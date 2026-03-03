package com.worksphere.secretary.telephony.application;

import com.worksphere.secretary.booking.infrastructure.eventstore.DomainEventStore;
import com.worksphere.secretary.booking.infrastructure.outbox.OutboxPublisher;
import com.worksphere.secretary.conversation.domain.model.CallerId;
import com.worksphere.secretary.conversation.repository.ConversationRepository;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.config.TwilioProperties;
import com.worksphere.secretary.telephony.domain.model.*;
import com.worksphere.secretary.telephony.infrastructure.security.RecordingTokenException;
import com.worksphere.secretary.telephony.infrastructure.security.RecordingTokenService;
import com.worksphere.secretary.telephony.infrastructure.twilio.TwilioCallManager;
import com.worksphere.secretary.telephony.repository.CallRepository;
import com.worksphere.secretary.telephony.repository.MediaStreamSessionRepository;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class CallServiceTest {

    @Mock
    private CallRepository callRepository;

    @Mock
    private ConversationRepository conversationRepository;

    @Mock
    private MediaStreamSessionRepository sessionRepository;

    @Mock
    private DomainEventStore eventStore;

    @Mock
    private OutboxPublisher outboxPublisher;

    @Mock
    private TwilioCallManager twilioCallManager;

    @Mock
    private CacheManager cacheManager;

    @Mock
    private Cache callsCache;

    @Mock
    private RecordingTokenService recordingTokenService;

    @Mock
    private TwilioProperties twilioProperties;

    private CallService callService;

    private UUID tenantId;
    private TwilioCallSid twilioSid;
    private CallerId callerId;

    @BeforeEach
    void setUp() {
        tenantId = UUID.randomUUID();
        twilioSid = TwilioCallSid.of("CA12345678901234567890123456789012");
        callerId = CallerId.of("+48123456789");
        callService = new CallService(callRepository, conversationRepository, sessionRepository,
                eventStore, outboxPublisher, twilioCallManager, cacheManager,
                recordingTokenService, twilioProperties);
        lenient().when(cacheManager.getCache("calls")).thenReturn(callsCache);
    }

    @Test
    void shouldCreateIncomingCall() {
        // Given
        when(callRepository.findByTwilioCallSid(anyString())).thenReturn(Optional.empty());
        when(callRepository.save(any(Call.class))).thenAnswer(i -> i.getArgument(0));

        // When
        Call call = callService.createIncomingCall(tenantId, twilioSid, callerId);

        // Then
        assertThat(call).isNotNull();
        assertThat(call.getStatus()).isEqualTo(CallStatus.INITIATED);
        assertThat(call.getDirection()).isEqualTo(CallDirection.INBOUND);
        verify(callRepository).save(any(Call.class));
    }

    @Test
    void shouldBeIdempotentWhenCreatingDuplicateCall() {
        // Given
        Call existingCall = Call.initiate(tenantId, twilioSid, callerId, null, CallDirection.INBOUND);
        when(callRepository.findByTwilioCallSid(twilioSid.value())).thenReturn(Optional.of(existingCall));

        // When
        Call call = callService.createIncomingCall(tenantId, twilioSid, callerId);

        // Then
        assertThat(call).isSameAs(existingCall);
        verify(callRepository, never()).save(any());
    }

    @Test
    void shouldUpdateCallStatusToInProgress() {
        // Given
        Call call = Call.initiate(tenantId, twilioSid, callerId, null, CallDirection.INBOUND);
        when(callRepository.findByTwilioCallSid(twilioSid.value())).thenReturn(Optional.of(call));
        when(callRepository.save(any(Call.class))).thenAnswer(i -> i.getArgument(0));

        // When
        Result<Void> result = callService.updateCallStatus(twilioSid, CallStatus.IN_PROGRESS, null);

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(call.getStatus()).isEqualTo(CallStatus.IN_PROGRESS);
        verify(callRepository).save(call);
    }

    @Test
    void shouldUpdateCallStatusToCompleted() {
        // Given
        Call call = Call.initiate(tenantId, twilioSid, callerId, null, CallDirection.INBOUND);
        call.answer();
        when(callRepository.findByTwilioCallSid(twilioSid.value())).thenReturn(Optional.of(call));
        when(callRepository.save(any(Call.class))).thenAnswer(i -> i.getArgument(0));

        // When
        Result<Void> result = callService.updateCallStatus(twilioSid, CallStatus.COMPLETED, 120);

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(call.getStatus()).isEqualTo(CallStatus.COMPLETED);
        assertThat(call.getDuration()).isEqualTo(120);
        verify(callRepository).save(call);
    }

    @Test
    void shouldUpdateCallStatusToFailed() {
        // Given
        Call call = Call.initiate(tenantId, twilioSid, callerId, null, CallDirection.INBOUND);
        when(callRepository.findByTwilioCallSid(twilioSid.value())).thenReturn(Optional.of(call));
        when(callRepository.save(any(Call.class))).thenAnswer(i -> i.getArgument(0));

        // When
        Result<Void> result = callService.updateCallStatus(twilioSid, CallStatus.FAILED, null);

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(call.getStatus()).isEqualTo(CallStatus.FAILED);
        verify(callRepository).save(call);
    }

    @Test
    void shouldIgnoreStatusCallbackForUntrackedCall() {
        // Given — call was never tracked (e.g. rejected before Call entity was created)
        when(callRepository.findByTwilioCallSid(twilioSid.value())).thenReturn(Optional.empty());

        // When — should return failure instead of throwing
        Result<Void> result = callService.updateCallStatus(twilioSid, CallStatus.IN_PROGRESS, null);

        // Then
        assertThat(result.isFailure()).isTrue();
        verify(callRepository, never()).save(any());
    }

    @Test
    void updateCallStatus_shouldReturnFailureForInvalidStateTransition() {
        // Given — COMPLETED call cannot be answered again
        Call call = Call.initiate(tenantId, twilioSid, callerId, null, CallDirection.INBOUND);
        call.answer();
        call.end(CallDuration.ofSeconds(60));
        when(callRepository.findByTwilioCallSid(twilioSid.value())).thenReturn(Optional.of(call));

        // When
        Result<Void> result = callService.updateCallStatus(twilioSid, CallStatus.IN_PROGRESS, null);

        // Then
        assertThat(result.isFailure()).isTrue();
        verify(callRepository, never()).save(any());
    }

    @Test
    void shouldAttachRecording() {
        // Given
        Call call = Call.initiate(tenantId, twilioSid, callerId, null, CallDirection.INBOUND);
        String recordingUrl = "https://api.twilio.com/recordings/RE123";
        String recordingSid = "RE12345678901234567890123456789012";
        int duration = 120;
        when(callRepository.findByTwilioCallSid(twilioSid.value())).thenReturn(Optional.of(call));
        when(callRepository.save(any(Call.class))).thenAnswer(i -> i.getArgument(0));

        // When
        Result<Void> result = callService.attachRecording(twilioSid, recordingUrl, duration, recordingSid);

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(call.hasRecording()).isTrue();
        assertThat(call.getRecordingUrl()).isEqualTo(recordingUrl);
        assertThat(call.getRecordingSid()).isEqualTo(recordingSid);
        verify(callRepository).save(call);
    }

    @Test
    void attachRecording_shouldReturnFailureForUntrackedSid() {
        // Given
        when(callRepository.findByTwilioCallSid(twilioSid.value())).thenReturn(Optional.empty());

        // When
        Result<Void> result = callService.attachRecording(twilioSid, "https://api.twilio.com/recordings/RE123", 60, "RE123");

        // Then
        assertThat(result.isFailure()).isTrue();
        verify(callRepository, never()).save(any());
    }

    @Test
    void shouldLinkConversation() {
        // Given
        Call call = Call.initiate(tenantId, twilioSid, callerId, null, CallDirection.INBOUND);
        UUID conversationId = UUID.randomUUID();
        when(callRepository.findByTwilioCallSid(twilioSid.value())).thenReturn(Optional.of(call));
        when(callRepository.save(any(Call.class))).thenAnswer(i -> i.getArgument(0));

        // When
        Result<Void> result = callService.linkConversation(twilioSid, conversationId);

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(call.isLinkedToConversation()).isTrue();
        assertThat(call.getConversationId()).isEqualTo(conversationId);
        verify(callRepository).save(call);
    }

    @Test
    void linkConversation_shouldReturnFailureWhenCallNotFound() {
        // Given
        when(callRepository.findByTwilioCallSid(twilioSid.value())).thenReturn(Optional.empty());

        // When
        Result<Void> result = callService.linkConversation(twilioSid, UUID.randomUUID());

        // Then
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent().get().asString().contains("Call not found");
        verify(callRepository, never()).save(any());
    }

    @Test
    void shouldGetCallByTwilioSid() {
        // Given
        Call call = Call.initiate(tenantId, twilioSid, callerId, null, CallDirection.INBOUND);
        when(callRepository.findByTwilioCallSid(twilioSid.value())).thenReturn(Optional.of(call));

        // When
        Optional<Call> result = callService.getCallByTwilioSid(twilioSid);

        // Then
        assertThat(result).isPresent();
        assertThat(result.get()).isEqualTo(call);
    }

    @Test
    void shouldGetCallByIdAndTenantId() {
        // Given
        Call call = Call.initiate(tenantId, twilioSid, callerId, null, CallDirection.INBOUND);
        UUID callId = call.getId();
        when(callRepository.findByIdAndTenantId(callId, tenantId)).thenReturn(Optional.of(call));

        // When
        Optional<Call> result = callService.getCall(callId, tenantId);

        // Then
        assertThat(result).isPresent();
        assertThat(result.get()).isEqualTo(call);
    }

    @Test
    void shouldGetActiveCalls() {
        // Given
        Call call1 = Call.initiate(tenantId, twilioSid, callerId, null, CallDirection.INBOUND);
        Call call2 = Call.initiate(tenantId, TwilioCallSid.of("CA22222222222222222222222222222222"), callerId, null, CallDirection.INBOUND);
        when(callRepository.findByTenantIdAndStatusInOrderByCreatedAtDesc(eq(tenantId), anyList()))
                .thenReturn(List.of(call1, call2));

        // When
        List<Call> activeCalls = callService.getActiveCalls(tenantId);

        // Then
        assertThat(activeCalls).hasSize(2);
    }

    @Test
    void shouldGetCallsPaginated() {
        // Given
        Call call = Call.initiate(tenantId, twilioSid, callerId, null, CallDirection.INBOUND);
        Page<Call> page = new PageImpl<>(List.of(call), PageRequest.of(0, 20), 1);
        when(callRepository.findByTenantIdOrderByCreatedAtDesc(eq(tenantId), any(Pageable.class)))
                .thenReturn(page);

        // When
        Page<Call> result = callService.getCallsPaginated(
                tenantId,
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                PageRequest.of(0, 20)
        );

        // Then
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getTotalElements()).isEqualTo(1);
    }

    @Test
    void shouldGetCallsPaginatedWithStatusFilter() {
        // Given
        Call call = Call.initiate(tenantId, twilioSid, callerId, null, CallDirection.INBOUND);
        call.answer();
        call.end(CallDuration.ofSeconds(120));
        Page<Call> page = new PageImpl<>(List.of(call), PageRequest.of(0, 20), 1);
        when(callRepository.findByTenantIdAndStatusOrderByCreatedAtDesc(eq(tenantId), eq(CallStatus.COMPLETED), any(Pageable.class)))
                .thenReturn(page);

        // When
        Page<Call> result = callService.getCallsPaginated(
                tenantId,
                Optional.of(CallStatus.COMPLETED),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                PageRequest.of(0, 20)
        );

        // Then
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().getFirst().getStatus()).isEqualTo(CallStatus.COMPLETED);
    }

    @Test
    void shouldDeleteRecording() {
        // Given
        Call call = Call.initiate(tenantId, twilioSid, callerId, null, CallDirection.INBOUND);
        call.answer();
        call.end(CallDuration.ofSeconds(120));
        String recordingSid = "RE12345678901234567890123456789012";
        call.attachRecording("https://api.twilio.com/recordings/" + recordingSid, 120, recordingSid);
        UUID callId = call.getId();
        when(callRepository.findByIdAndTenantId(callId, tenantId)).thenReturn(Optional.of(call));
        when(callRepository.save(any(Call.class))).thenAnswer(i -> i.getArgument(0));
        when(twilioCallManager.deleteRecording(recordingSid)).thenReturn(Result.success(null));

        // When
        Result<Void> result = callService.deleteRecording(callId, tenantId);

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(call.hasRecording()).isFalse();
        verify(twilioCallManager).deleteRecording(recordingSid);
        verify(callRepository).save(call);
    }

    @Test
    void shouldFailDeleteRecordingWhenTwilioApiFails() {
        // Given
        Call call = Call.initiate(tenantId, twilioSid, callerId, null, CallDirection.INBOUND);
        call.answer();
        call.end(CallDuration.ofSeconds(120));
        String recordingSid = "RE12345678901234567890123456789012";
        call.attachRecording("https://api.twilio.com/recordings/" + recordingSid, 120, recordingSid);
        UUID callId = call.getId();
        when(callRepository.findByIdAndTenantId(callId, tenantId)).thenReturn(Optional.of(call));
        when(twilioCallManager.deleteRecording(recordingSid)).thenReturn(Result.failure("API error"));

        // When
        Result<Void> result = callService.deleteRecording(callId, tenantId);

        // Then
        assertThat(result.isFailure()).isTrue();
        assertThat(call.hasRecording()).isTrue(); // local record preserved for retry
        verify(twilioCallManager).deleteRecording(recordingSid);
        verify(callRepository, never()).save(call);
    }

    @Test
    void shouldDeleteRecordingLocallyWhenSidUnavailable() {
        // Given — legacy record: no stored SID, URL with no Twilio SID pattern
        Call call = Call.initiate(tenantId, twilioSid, callerId, null, CallDirection.INBOUND);
        call.answer();
        call.end(CallDuration.ofSeconds(120));
        call.attachRecording("https://storage.example.com/audio.mp3", 120, null);
        UUID callId = call.getId();
        when(callRepository.findByIdAndTenantId(callId, tenantId)).thenReturn(Optional.of(call));
        when(callRepository.save(any(Call.class))).thenAnswer(i -> i.getArgument(0));

        // When
        Result<Void> result = callService.deleteRecording(callId, tenantId);

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(call.hasRecording()).isFalse(); // local DB cleared
        verify(twilioCallManager, never()).deleteRecording(anyString()); // no Twilio call
        verify(callRepository).save(call);
    }

    @Test
    void shouldFailToDeleteRecordingWhenCallNotFound() {
        // Given
        UUID callId = UUID.randomUUID();
        when(callRepository.findByIdAndTenantId(callId, tenantId)).thenReturn(Optional.empty());

        // When
        Result<Void> result = callService.deleteRecording(callId, tenantId);

        // Then
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent()
                .get().asString().contains("not found");
    }

    @Test
    void shouldFailToDeleteRecordingWhenNoRecording() {
        // Given
        Call call = Call.initiate(tenantId, twilioSid, callerId, null, CallDirection.INBOUND);
        UUID callId = call.getId();
        when(callRepository.findByIdAndTenantId(callId, tenantId)).thenReturn(Optional.of(call));

        // When
        Result<Void> result = callService.deleteRecording(callId, tenantId);

        // Then
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent()
                .get().asString().contains("no recording");
    }

    @Test
    void shouldGetRecordingUrl_returnsSignedProxyUrl() {
        // Given
        Call call = Call.initiate(tenantId, twilioSid, callerId, null, CallDirection.INBOUND);
        call.answer();
        call.end(CallDuration.ofSeconds(120));
        String recordingSid = "RE12345678901234567890123456789099";
        call.attachRecording("https://api.twilio.com/recordings/" + recordingSid, 120, recordingSid);
        UUID callId = call.getId();
        when(callRepository.findByIdAndTenantId(callId, tenantId)).thenReturn(Optional.of(call));
        when(recordingTokenService.generateToken(callId, tenantId, recordingSid)).thenReturn("jwt.token.here");
        when(twilioProperties.webhookBaseUrl()).thenReturn("https://webhook.example.com");

        // When
        Result<String> result = callService.getRecordingUrl(callId, tenantId);

        // Then
        assertThat(result.isSuccess()).isTrue();
        String url = result.getValue().orElseThrow();
        assertThat(url).startsWith("https://webhook.example.com/api/telephony/calls/");
        assertThat(url).contains("/recording/download?token=jwt.token.here");
        verify(recordingTokenService).generateToken(callId, tenantId, recordingSid);
    }

    @Test
    void shouldGetRecordingUrl_failsWhenRecordingSidIsNull() {
        // Given — recording attached without a SID (legacy record)
        Call call = Call.initiate(tenantId, twilioSid, callerId, null, CallDirection.INBOUND);
        call.attachRecording("https://api.twilio.com/recordings/RE123", 120, null);
        UUID callId = call.getId();
        when(callRepository.findByIdAndTenantId(callId, tenantId)).thenReturn(Optional.of(call));

        // When
        Result<String> result = callService.getRecordingUrl(callId, tenantId);

        // Then
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent().get().asString().contains("Recording SID unavailable");
    }

    @Test
    void streamRecording_validToken_returnsAudioBytes() {
        // Given
        UUID callId = UUID.randomUUID();
        String token = "valid.jwt.token";
        String recordingSid = "RE12345678901234567890123456789099";
        byte[] audioBytes = new byte[]{1, 2, 3};

        Claims claims = mock(Claims.class);
        when(claims.get("cid", String.class)).thenReturn(callId.toString());
        when(claims.get("rid", String.class)).thenReturn(recordingSid);
        when(recordingTokenService.validateAndExtract(token)).thenReturn(claims);
        when(twilioCallManager.downloadRecording(recordingSid)).thenReturn(Result.success(audioBytes));

        // When
        Result<byte[]> result = callService.streamRecording(callId, token);

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isPresent().get().isEqualTo(audioBytes);
        verify(twilioCallManager).downloadRecording(recordingSid);
    }

    @Test
    void streamRecording_invalidToken_returnsFailure() {
        // Given
        UUID callId = UUID.randomUUID();
        String token = "invalid.token";
        when(recordingTokenService.validateAndExtract(token))
                .thenThrow(new RecordingTokenException("Invalid or expired recording token"));

        // When
        Result<byte[]> result = callService.streamRecording(callId, token);

        // Then
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent()
                .get().asString().contains("Invalid or expired recording token");
        verify(twilioCallManager, never()).downloadRecording(anyString());
    }

    @Test
    void streamRecording_tokenCallIdMismatch_returnsFailure() {
        // Given
        UUID callId = UUID.randomUUID();
        UUID differentCallId = UUID.randomUUID();
        String token = "mismatched.jwt.token";

        Claims claims = mock(Claims.class);
        when(claims.get("cid", String.class)).thenReturn(differentCallId.toString());

        when(recordingTokenService.validateAndExtract(token)).thenReturn(claims);

        // When
        Result<byte[]> result = callService.streamRecording(callId, token);

        // Then
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent()
                .get().asString().contains("Invalid or expired recording token");
        verify(twilioCallManager, never()).downloadRecording(anyString());
    }

    @Test
    void shouldGetStatistics() {
        // Given
        when(callRepository.countByTenantId(tenantId)).thenReturn(100L);
        when(callRepository.countByTenantIdAndStatus(tenantId, CallStatus.COMPLETED)).thenReturn(80L);
        when(callRepository.countByTenantIdAndStatus(tenantId, CallStatus.FAILED)).thenReturn(15L);
        when(callRepository.countByTenantIdAndStatus(tenantId, CallStatus.NO_ANSWER)).thenReturn(5L);
        when(callRepository.countByTenantIdAndStatusIn(eq(tenantId), anyList())).thenReturn(0L);
        when(callRepository.findCallsWithRecordings(eq(tenantId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 1), 60L));
        when(callRepository.getAverageDuration(tenantId)).thenReturn(180.5);
        when(callRepository.getTotalDuration(tenantId)).thenReturn(14440);
        when(callRepository.findTopCallers(eq(tenantId), any(Pageable.class)))
                .thenReturn(List.of(
                        new Object[]{"+48123456789", 50L},
                        new Object[]{"+48987654321", 30L}
                ));

        // When
        CallStatistics stats = callService.getStatistics(tenantId);

        // Then
        assertThat(stats.totalCalls()).isEqualTo(100);
        assertThat(stats.completedCalls()).isEqualTo(80);
        assertThat(stats.failedCalls()).isEqualTo(15);
        assertThat(stats.noAnswerCalls()).isEqualTo(5);
        assertThat(stats.callsWithRecording()).isEqualTo(60);
        assertThat(stats.averageDuration()).isEqualTo(180.5);
        assertThat(stats.totalDuration()).isEqualTo(14440);
        assertThat(stats.topCallersRaw()).hasSize(2);
    }

    // --- Cache invalidation tests ---

    @Test
    void updateCallStatus_shouldEvictIdBasedCacheKey() {
        // Given
        Call call = Call.initiate(tenantId, twilioSid, callerId, null, CallDirection.INBOUND);
        when(callRepository.findByTwilioCallSid(twilioSid.value())).thenReturn(Optional.of(call));
        when(callRepository.save(any(Call.class))).thenAnswer(i -> i.getArgument(0));

        // When
        callService.updateCallStatus(twilioSid, CallStatus.IN_PROGRESS, null);

        // Then — programmatic eviction of the id-based key (fixes the stale-read bug;
        // @CacheEvict on the method handles the twilioCallSid key via Spring AOP)
        verify(callsCache).evict(call.getId().toString() + "-" + tenantId.toString());
    }

    @Test
    void attachRecording_shouldEvictIdBasedCacheKey() {
        // Given
        Call call = Call.initiate(tenantId, twilioSid, callerId, null, CallDirection.INBOUND);
        when(callRepository.findByTwilioCallSid(twilioSid.value())).thenReturn(Optional.of(call));
        when(callRepository.save(any(Call.class))).thenAnswer(i -> i.getArgument(0));

        // When
        callService.attachRecording(twilioSid, "https://api.twilio.com/recordings/RE123", 120, "RE123");

        // Then
        verify(callsCache).evict(call.getId().toString() + "-" + tenantId.toString());
    }

    @Test
    void linkConversation_shouldEvictIdBasedCacheKey() {
        // Given
        Call call = Call.initiate(tenantId, twilioSid, callerId, null, CallDirection.INBOUND);
        UUID conversationId = UUID.randomUUID();
        when(callRepository.findByTwilioCallSid(twilioSid.value())).thenReturn(Optional.of(call));
        when(callRepository.save(any(Call.class))).thenAnswer(i -> i.getArgument(0));

        // When
        callService.linkConversation(twilioSid, conversationId);

        // Then
        verify(callsCache).evict(call.getId().toString() + "-" + tenantId.toString());
    }

    @Test
    void deleteRecording_shouldEvictSidBasedCacheKey() {
        // Given
        Call call = Call.initiate(tenantId, twilioSid, callerId, null, CallDirection.INBOUND);
        call.answer();
        call.end(CallDuration.ofSeconds(120));
        String recordingSid = "RE12345678901234567890123456789012";
        call.attachRecording("https://api.twilio.com/recordings/" + recordingSid, 120, recordingSid);
        UUID callId = call.getId();
        when(callRepository.findByIdAndTenantId(callId, tenantId)).thenReturn(Optional.of(call));
        when(callRepository.save(any(Call.class))).thenAnswer(i -> i.getArgument(0));
        when(twilioCallManager.deleteRecording(recordingSid)).thenReturn(Result.success(null));

        // When
        callService.deleteRecording(callId, tenantId);

        // Then — programmatic eviction of the twilioCallSid key (fixes the stale-read bug;
        // @CacheEvict on the method handles the id-based key via Spring AOP)
        verify(callsCache).evict(twilioSid.value());
    }
}
