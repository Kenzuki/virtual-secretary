package com.worksphere.secretary.telephony.repository;

import com.worksphere.secretary.conversation.domain.model.CallerId;
import com.worksphere.secretary.telephony.domain.model.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

@DataJpaTest
@ActiveProfiles("test")
class CallRepositoryTest {

    @Autowired
    private CallRepository callRepository;

    @Test
    void shouldSaveAndFindCall() {
        // Given
        UUID tenantId = UUID.randomUUID();
        TwilioCallSid twilioSid = TwilioCallSid.of("CA12345678901234567890123456789012");
        CallerId callerId = CallerId.of("+48123456789");

        Call call = Call.initiate(tenantId, twilioSid, callerId, null, CallDirection.INBOUND);

        // When
        Call saved = callRepository.save(call);

        // Then
        assertThat(saved.getId()).isNotNull();
        assertThat(callRepository.findByTwilioCallSid(twilioSid.value())).isPresent();
    }

    @Test
    void shouldFindByTwilioCallSid() {
        // Given
        UUID tenantId = UUID.randomUUID();
        TwilioCallSid twilioSid = TwilioCallSid.of("CA12345678901234567890123456789012");
        Call call = createCall(tenantId, twilioSid.value());
        callRepository.save(call);

        // When
        Optional<Call> found = callRepository.findByTwilioCallSid(twilioSid.value());

        // Then
        assertThat(found).isPresent();
        assertThat(found.get().getTwilioCallSid()).isEqualTo(twilioSid);
    }

    @Test
    void shouldFindByIdAndTenantId() {
        // Given
        UUID tenantId = UUID.randomUUID();
        Call call = createCall(tenantId, "CA11111111111111111111111111111111");
        Call saved = callRepository.save(call);

        // When
        Optional<Call> found = callRepository.findByIdAndTenantId(saved.getId(), tenantId);

        // Then
        assertThat(found).isPresent();
        assertThat(found.get().getId()).isEqualTo(saved.getId());
    }

    @Test
    void shouldNotFindCallFromDifferentTenant() {
        // Given
        UUID tenantId1 = UUID.randomUUID();
        UUID tenantId2 = UUID.randomUUID();
        Call call = createCall(tenantId1, "CA11111111111111111111111111111111");
        Call saved = callRepository.save(call);

        // When
        Optional<Call> found = callRepository.findByIdAndTenantId(saved.getId(), tenantId2);

        // Then
        assertThat(found).isEmpty();
    }

    @Test
    void shouldFindByTenantIdWithPagination() {
        // Given
        UUID tenantId = UUID.randomUUID();
        createTestCalls(tenantId, 25);

        // When
        Page<Call> page1 = callRepository.findByTenantIdOrderByCreatedAtDesc(
                tenantId,
                PageRequest.of(0, 20)
        );

        // Then
        assertThat(page1.getTotalElements()).isEqualTo(25);
        assertThat(page1.getTotalPages()).isEqualTo(2);
        assertThat(page1.getContent()).hasSize(20);
        assertThat(page1.hasNext()).isTrue();
    }

    @Test
    void shouldFilterByStatus() {
        // Given
        UUID tenantId = UUID.randomUUID();
        Call call1 = createCall(tenantId, "CA11111111111111111111111111111111");
        Call call2 = createCall(tenantId, "CA22222222222222222222222222222222");
        call2.answer().getValue().orElseThrow();

        callRepository.saveAll(List.of(call1, call2));

        // When
        List<Call> initiated = callRepository.findByTenantIdAndStatusInOrderByCreatedAtDesc(
                tenantId,
                List.of(CallStatus.INITIATED)
        );

        // Then
        assertThat(initiated).hasSize(1);
        assertThat(initiated.getFirst().getStatus()).isEqualTo(CallStatus.INITIATED);
    }

    @Test
    void shouldFilterByStatusWithPagination() {
        // Given
        UUID tenantId = UUID.randomUUID();
        for (int i = 0; i < 15; i++) {
            Call call = createCall(tenantId, String.format("CA%032d", i));
            call.answer().getValue().orElseThrow();
            call.end(CallDuration.ofSeconds(120)).getValue().orElseThrow();
            callRepository.save(call);
        }

        // When
        Page<Call> page = callRepository.findByTenantIdAndStatusOrderByCreatedAtDesc(
                tenantId,
                CallStatus.COMPLETED,
                PageRequest.of(0, 10)
        );

        // Then
        assertThat(page.getTotalElements()).isEqualTo(15);
        assertThat(page.getContent()).hasSize(10);
        assertThat(page.getContent()).allMatch(c -> c.getStatus() == CallStatus.COMPLETED);
    }

    @Test
    void shouldFilterByCallerId() {
        // Given
        UUID tenantId = UUID.randomUUID();
        String callerId1 = "+48123456789";
        String callerId2 = "+48987654321";

        Call call1 = Call.initiate(tenantId, TwilioCallSid.of("CA11111111111111111111111111111111"),
                CallerId.of(callerId1), null, CallDirection.INBOUND);
        Call call2 = Call.initiate(tenantId, TwilioCallSid.of("CA22222222222222222222222222222222"),
                CallerId.of(callerId2), null, CallDirection.INBOUND);

        callRepository.saveAll(List.of(call1, call2));

        // When
        List<Call> calls = callRepository.findByTenantIdAndCallerIdOrderByCreatedAtDesc(
                tenantId,
                callerId1
        );

        // Then
        assertThat(calls).hasSize(1);
        assertThat(calls.getFirst().getCallerId().phoneNumber()).isEqualTo(callerId1);
    }

    @Test
    void shouldFilterByCallerIdWithPagination() {
        // Given
        UUID tenantId = UUID.randomUUID();
        String callerId = "+48123456789";

        for (int i = 0; i < 12; i++) {
            Call call = Call.initiate(tenantId, TwilioCallSid.of(String.format("CA%032d", i)),
                    CallerId.of(callerId), null, CallDirection.INBOUND);
            callRepository.save(call);
        }

        // When
        Page<Call> page = callRepository.findByTenantIdAndCallerIdOrderByCreatedAtDesc(
                tenantId,
                callerId,
                PageRequest.of(0, 10)
        );

        // Then
        assertThat(page.getTotalElements()).isEqualTo(12);
        assertThat(page.getContent()).hasSize(10);
    }

    @Test
    void shouldFilterByDateRange() {
        // Given
        UUID tenantId = UUID.randomUUID();
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime yesterday = now.minusDays(1);
        LocalDateTime tomorrow = now.plusDays(1);

        Call call = createCall(tenantId, "CA11111111111111111111111111111111");
        callRepository.save(call);

        // When
        List<Call> calls = callRepository.findByTenantIdAndCreatedAtBetween(
                tenantId,
                yesterday,
                tomorrow
        );

        // Then
        assertThat(calls).hasSize(1);
    }

    @Test
    void shouldFilterByDateRangeWithPagination() {
        // Given
        UUID tenantId = UUID.randomUUID();
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime yesterday = now.minusDays(1);
        LocalDateTime tomorrow = now.plusDays(1);

        createTestCalls(tenantId, 15);

        // When
        Page<Call> page = callRepository.findByTenantIdAndCreatedAtBetweenOrderByCreatedAtDesc(
                tenantId,
                yesterday,
                tomorrow,
                PageRequest.of(0, 10)
        );

        // Then
        assertThat(page.getTotalElements()).isEqualTo(15);
        assertThat(page.getContent()).hasSize(10);
    }

    @Test
    void shouldFindCallsWithRecordings() {
        // Given
        UUID tenantId = UUID.randomUUID();
        Call call1 = createCall(tenantId, "CA11111111111111111111111111111111");
        call1.answer().getValue().orElseThrow();
        call1.end(CallDuration.ofSeconds(120)).getValue().orElseThrow();
        call1.attachRecording("https://api.twilio.com/recordings/RE123", 120, null);

        Call call2 = createCall(tenantId, "CA22222222222222222222222222222222");

        callRepository.saveAll(List.of(call1, call2));

        // When
        List<Call> callsWithRecordings = callRepository.findCallsWithRecordings(tenantId);

        // Then
        assertThat(callsWithRecordings).hasSize(1);
        assertThat(callsWithRecordings.getFirst().hasRecording()).isTrue();
    }

    @Test
    void shouldFindCallsWithRecordingsPaginated() {
        // Given
        UUID tenantId = UUID.randomUUID();
        for (int i = 0; i < 15; i++) {
            Call call = createCall(tenantId, String.format("CA%032d", i));
            call.answer().getValue().orElseThrow();
            call.end(CallDuration.ofSeconds(120)).getValue().orElseThrow();
            call.attachRecording("https://api.twilio.com/recordings/RE" + i, 120, null);
            callRepository.save(call);
        }

        // When
        Page<Call> page = callRepository.findCallsWithRecordings(
                tenantId,
                PageRequest.of(0, 10)
        );

        // Then
        assertThat(page.getTotalElements()).isEqualTo(15);
        assertThat(page.getContent()).hasSize(10);
        assertThat(page.getContent()).allMatch(Call::hasRecording);
    }

    @Test
    void shouldFindByConversationId() {
        // Given
        UUID tenantId = UUID.randomUUID();
        UUID conversationId = UUID.randomUUID();

        Call call1 = createCall(tenantId, "CA11111111111111111111111111111111");
        call1.linkConversation(conversationId);

        Call call2 = createCall(tenantId, "CA22222222222222222222222222222222");

        callRepository.saveAll(List.of(call1, call2));

        // When
        List<Call> calls = callRepository.findByConversationId(conversationId);

        // Then
        assertThat(calls).hasSize(1);
        assertThat(calls.getFirst().getConversationId()).isEqualTo(conversationId);
    }

    @Test
    void shouldCountByTenantId() {
        // Given
        UUID tenantId = UUID.randomUUID();
        createTestCalls(tenantId, 10);

        // When
        long count = callRepository.countByTenantId(tenantId);

        // Then
        assertThat(count).isEqualTo(10);
    }

    @Test
    void shouldCountByTenantIdAndStatus() {
        // Given
        UUID tenantId = UUID.randomUUID();
        for (int i = 0; i < 8; i++) {
            Call call = createCall(tenantId, String.format("CA%032d", i));
            call.answer().getValue().orElseThrow();
            call.end(CallDuration.ofSeconds(120)).getValue().orElseThrow();
            callRepository.save(call);
        }
        for (int i = 8; i < 10; i++) {
            Call call = createCall(tenantId, String.format("CA%032d", i));
            callRepository.save(call);
        }

        // When
        long completedCount = callRepository.countByTenantIdAndStatus(tenantId, CallStatus.COMPLETED);
        long initiatedCount = callRepository.countByTenantIdAndStatus(tenantId, CallStatus.INITIATED);

        // Then
        assertThat(completedCount).isEqualTo(8);
        assertThat(initiatedCount).isEqualTo(2);
    }

    @Test
    void shouldCountByTenantIdAndStatusIn() {
        // Given
        UUID tenantId = UUID.randomUUID();
        Call call1 = createCall(tenantId, "CA11111111111111111111111111111111");
        Call call2 = createCall(tenantId, "CA22222222222222222222222222222222");
        call2.answer().getValue().orElseThrow();

        callRepository.saveAll(List.of(call1, call2));

        // When
        long activeCount = callRepository.countByTenantIdAndStatusIn(
                tenantId,
                List.of(CallStatus.INITIATED, CallStatus.IN_PROGRESS)
        );

        // Then
        assertThat(activeCount).isEqualTo(2);
    }

    @Test
    void shouldGetAverageDuration() {
        // Given
        UUID tenantId = UUID.randomUUID();
        Call call1 = createCall(tenantId, "CA11111111111111111111111111111111");
        call1.answer().getValue().orElseThrow();
        call1.end(CallDuration.ofSeconds(100)).getValue().orElseThrow();

        Call call2 = createCall(tenantId, "CA22222222222222222222222222222222");
        call2.answer().getValue().orElseThrow();
        call2.end(CallDuration.ofSeconds(200)).getValue().orElseThrow();

        callRepository.saveAll(List.of(call1, call2));

        // When
        Double avgDuration = callRepository.getAverageDuration(tenantId);

        // Then
        assertThat(avgDuration).isEqualTo(150.0);
    }

    @Test
    void shouldGetTotalDuration() {
        // Given
        UUID tenantId = UUID.randomUUID();
        Call call1 = createCall(tenantId, "CA11111111111111111111111111111111");
        call1.answer().getValue().orElseThrow();
        call1.end(CallDuration.ofSeconds(100)).getValue().orElseThrow();

        Call call2 = createCall(tenantId, "CA22222222222222222222222222222222");
        call2.answer().getValue().orElseThrow();
        call2.end(CallDuration.ofSeconds(200)).getValue().orElseThrow();

        callRepository.saveAll(List.of(call1, call2));

        // When
        Integer totalDuration = callRepository.getTotalDuration(tenantId);

        // Then
        assertThat(totalDuration).isEqualTo(300);
    }

    @Test
    void shouldFindTopCallers() {
        // Given
        UUID tenantId = UUID.randomUUID();
        String caller1 = "+48123456789";
        String caller2 = "+48987654321";

        for (int i = 0; i < 5; i++) {
            Call call = Call.initiate(tenantId, TwilioCallSid.of(String.format("CA1%031d", i)),
                    CallerId.of(caller1), null, CallDirection.INBOUND);
            callRepository.save(call);
        }

        for (int i = 0; i < 3; i++) {
            Call call = Call.initiate(tenantId, TwilioCallSid.of(String.format("CA2%031d", i)),
                    CallerId.of(caller2), null, CallDirection.INBOUND);
            callRepository.save(call);
        }

        // When
        List<Object[]> topCallers = callRepository.findTopCallers(tenantId, PageRequest.of(0, 10));

        // Then
        assertThat(topCallers).hasSize(2);
        assertThat(topCallers.get(0)[0]).isEqualTo(caller1);
        assertThat(((Number) topCallers.get(0)[1]).longValue()).isEqualTo(5L);
        assertThat(topCallers.get(1)[0]).isEqualTo(caller2);
        assertThat(((Number) topCallers.get(1)[1]).longValue()).isEqualTo(3L);
    }

    @Test
    void shouldCheckIfCallExists() {
        // Given
        UUID tenantId = UUID.randomUUID();
        TwilioCallSid twilioSid = TwilioCallSid.of("CA12345678901234567890123456789012");
        Call call = createCall(tenantId, twilioSid.value());
        callRepository.save(call);

        // When
        boolean exists = callRepository.existsByTwilioCallSid(twilioSid.value());
        boolean notExists = callRepository.existsByTwilioCallSid("CA99999999999999999999999999999999");

        // Then
        assertThat(exists).isTrue();
        assertThat(notExists).isFalse();
    }

    // Helper methods

    private void createTestCalls(UUID tenantId, int count) {
        for (int i = 0; i < count; i++) {
            String sid = String.format("CA%032d", i);
            Call call = createCall(tenantId, sid);
            callRepository.save(call);
        }
    }

    private Call createCall(UUID tenantId, String twilioSid) {
        return Call.initiate(
                tenantId,
                TwilioCallSid.of(twilioSid),
                CallerId.of("+48123456789"),
                null,
                CallDirection.INBOUND
        );
    }
}
