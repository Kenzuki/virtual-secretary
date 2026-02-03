package com.worksphere.secretary.conversation.application;

import com.worksphere.secretary.conversation.domain.model.ConversationId;
import com.worksphere.secretary.conversation.domain.model.ConversationTokenUsage;
import com.worksphere.secretary.conversation.infrastructure.nlu.claude.TokenUsage;
import com.worksphere.secretary.conversation.repository.TokenUsageRepository;
import com.worksphere.secretary.domain.common.TenantId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for TokenUsageService.
 */
@ExtendWith(MockitoExtension.class)
class TokenUsageServiceTest {

    @Mock
    private TokenUsageRepository repository;

    private TokenUsageService service;

    private TenantId tenantId;
    private ConversationId conversationId;

    @BeforeEach
    void setUp() {
        service = new TokenUsageService(repository);
        tenantId = TenantId.generate();
        conversationId = ConversationId.generate();
    }

    @Test
    void shouldRecordUsage() {
        TokenUsage usage = TokenUsage.of(100, 50);
        String modelName = "claude-3-5-sonnet-20241022";

        service.recordUsage(tenantId, conversationId, usage, modelName);

        ArgumentCaptor<ConversationTokenUsage> captor = ArgumentCaptor.forClass(ConversationTokenUsage.class);
        verify(repository).save(captor.capture());

        ConversationTokenUsage saved = captor.getValue();
        assertThat(saved.getTenantId()).isEqualTo(tenantId.value());
        assertThat(saved.getConversationId()).isEqualTo(conversationId.value());
        assertThat(saved.getPromptTokens()).isEqualTo(100);
        assertThat(saved.getCompletionTokens()).isEqualTo(50);
        assertThat(saved.getTotalTokens()).isEqualTo(150);
        assertThat(saved.getModelName()).isEqualTo(modelName);
    }

    @Test
    void shouldHandleNullConversationId() {
        TokenUsage usage = TokenUsage.of(100, 50);
        String modelName = "claude-3-5-sonnet-20241022";

        service.recordUsage(tenantId, null, usage, modelName);

        ArgumentCaptor<ConversationTokenUsage> captor = ArgumentCaptor.forClass(ConversationTokenUsage.class);
        verify(repository).save(captor.capture());

        ConversationTokenUsage saved = captor.getValue();
        assertThat(saved.getConversationId()).isNull();
    }

    @Test
    void shouldSkipRecordingForEmptyUsage() {
        TokenUsage emptyUsage = TokenUsage.empty();

        service.recordUsage(tenantId, conversationId, emptyUsage, "model");

        verify(repository, never()).save(any());
    }

    @Test
    void shouldSkipRecordingForNullUsage() {
        service.recordUsage(tenantId, conversationId, null, "model");

        verify(repository, never()).save(any());
    }

    @Test
    void shouldGetUsageStatistics() {
        Instant since = Instant.now().minus(7, ChronoUnit.DAYS);
        UUID tenantUuid = tenantId.value();

        when(repository.sumTokensByTenantSince(tenantUuid, since)).thenReturn(10000L);
        when(repository.countRequestsByTenantSince(tenantUuid, since)).thenReturn(50L);
        when(repository.sumPromptTokensByTenantSince(tenantUuid, since)).thenReturn(6000L);
        when(repository.sumCompletionTokensByTenantSince(tenantUuid, since)).thenReturn(4000L);

        TokenUsageService.UsageStatistics stats = service.getUsageStatistics(tenantId, since);

        assertThat(stats.totalTokens()).isEqualTo(10000L);
        assertThat(stats.requestCount()).isEqualTo(50L);
        assertThat(stats.promptTokens()).isEqualTo(6000L);
        assertThat(stats.completionTokens()).isEqualTo(4000L);
        assertThat(stats.averageTokensPerRequest()).isEqualTo(200.0);
    }

    @Test
    void shouldHandleZeroRequestsInStatistics() {
        Instant since = Instant.now().minus(7, ChronoUnit.DAYS);
        UUID tenantUuid = tenantId.value();

        when(repository.sumTokensByTenantSince(tenantUuid, since)).thenReturn(0L);
        when(repository.countRequestsByTenantSince(tenantUuid, since)).thenReturn(0L);
        when(repository.sumPromptTokensByTenantSince(tenantUuid, since)).thenReturn(0L);
        when(repository.sumCompletionTokensByTenantSince(tenantUuid, since)).thenReturn(0L);

        TokenUsageService.UsageStatistics stats = service.getUsageStatistics(tenantId, since);

        assertThat(stats.totalTokens()).isEqualTo(0L);
        assertThat(stats.requestCount()).isEqualTo(0L);
        assertThat(stats.averageTokensPerRequest()).isEqualTo(0.0);
    }

    @Test
    void shouldCalculateAverageCorrectly() {
        Instant since = Instant.now().minus(1, ChronoUnit.DAYS);
        UUID tenantUuid = tenantId.value();

        when(repository.sumTokensByTenantSince(tenantUuid, since)).thenReturn(1500L);
        when(repository.countRequestsByTenantSince(tenantUuid, since)).thenReturn(10L);
        when(repository.sumPromptTokensByTenantSince(tenantUuid, since)).thenReturn(1000L);
        when(repository.sumCompletionTokensByTenantSince(tenantUuid, since)).thenReturn(500L);

        TokenUsageService.UsageStatistics stats = service.getUsageStatistics(tenantId, since);

        assertThat(stats.averageTokensPerRequest()).isEqualTo(150.0);
    }
}
