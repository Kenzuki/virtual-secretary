package com.worksphere.secretary.conversation.application;

import com.worksphere.secretary.booking.infrastructure.eventstore.DomainEventStore;
import com.worksphere.secretary.booking.infrastructure.outbox.OutboxPublisher;
import com.worksphere.secretary.conversation.config.ConversationMessageProperties;
import com.worksphere.secretary.conversation.config.ConversationProperties;
import com.worksphere.secretary.conversation.domain.model.*;
import com.worksphere.secretary.conversation.domain.service.*;
import com.worksphere.secretary.conversation.domain.service.nlu.NLUResult;
import com.worksphere.secretary.conversation.domain.service.nlu.NaturalLanguageUnderstanding;
import com.worksphere.secretary.conversation.infrastructure.cache.RedisConversationCache;
import com.worksphere.secretary.conversation.repository.ConversationRepository;
import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.util.Collections;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Unit tests verifying that ConversationApplicationService always evicts from cache after
 * every save — regardless of conversation state — to prevent stale {@code @Version} values
 * from causing {@code ObjectOptimisticLockingFailureException} on the next write.
 */
@ExtendWith(MockitoExtension.class)
class ConversationApplicationServiceCacheTest {

    @Mock private ConversationRepository repository;
    @Mock private RedisConversationCache cache;
    @Mock private SlotValidator slotValidator;
    @Mock private ConversationOrchestrator orchestrator;
    @Mock private NaturalLanguageUnderstanding nlu;
    @Mock private SlotFillingEngine slotFillingEngine;
    @Mock private ActionOrchestrationService actionOrchestrationService;
    @Mock private DomainEventStore eventStore;
    @Mock private OutboxPublisher outboxPublisher;

    private ConversationApplicationService service;

    private UUID tenantId;
    private CallerId callerId;

    @BeforeEach
    void setUp() {
        service = new ConversationApplicationService(
                repository, cache, slotValidator, orchestrator, nlu,
                slotFillingEngine, actionOrchestrationService, eventStore, outboxPublisher,
                Clock.systemDefaultZone(), ConversationMessageProperties.withDefaults(),
                new ConversationProperties()
        );
        tenantId = UUID.randomUUID();
        callerId = CallerId.of("+48123456789");
    }

    // -----------------------------------------------------------------------
    // transitionState — terminal state → evict
    // -----------------------------------------------------------------------

    @Test
    void transitionToTerminalState_evictsFromCache() {
        Conversation conversation = Conversation.start(tenantId, callerId);
        UUID conversationId = conversation.getId();

        when(cache.get(tenantId, conversationId)).thenReturn(Optional.empty());
        when(repository.findByIdAndTenantId(conversationId, tenantId)).thenReturn(Optional.of(conversation));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.transitionState(tenantId, conversationId, ConversationState.GOODBYE);

        verify(cache).evict(tenantId, conversationId);
        verify(cache, never()).put(eq(tenantId), any());
    }

    // -----------------------------------------------------------------------
    // transitionState — non-terminal state → evict (always evict to avoid stale @Version)
    // -----------------------------------------------------------------------

    @Test
    void transitionToNonTerminalState_evictsFromCache() {
        Conversation conversation = Conversation.start(tenantId, callerId);
        UUID conversationId = conversation.getId();

        when(cache.get(tenantId, conversationId)).thenReturn(Optional.empty());
        when(repository.findByIdAndTenantId(conversationId, tenantId)).thenReturn(Optional.of(conversation));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.transitionState(tenantId, conversationId, ConversationState.INFO_QUERY);

        verify(cache).evict(tenantId, conversationId);
        verify(cache, never()).put(eq(tenantId), any());
    }

    // -----------------------------------------------------------------------
    // processUserUtterance — active conversation → evict (always evict to avoid stale @Version)
    // -----------------------------------------------------------------------

    @Test
    void processUserUtterance_onActiveConversation_evictsFromCache() {
        Conversation conversation = Conversation.start(tenantId, callerId);
        UUID conversationId = conversation.getId();

        when(cache.get(tenantId, conversationId)).thenReturn(Optional.empty());
        when(repository.findByIdAndTenantId(conversationId, tenantId)).thenReturn(Optional.of(conversation));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.processUserUtterance(
                tenantId,
                conversationId,
                "Hello",
                Intent.of(IntentType.GREETING),
                Collections.emptyMap(),
                Confidence.of(0.9)
        );

        verify(cache).evict(tenantId, conversationId);
        verify(cache, never()).put(eq(tenantId), any());
    }

    // -----------------------------------------------------------------------
    // processUtteranceWithOrchestration — suggestedState=GOODBYE → evict
    // -----------------------------------------------------------------------

    @Test
    void processUtteranceWithOrchestration_terminalOutcome_evictsFromCache() {
        Conversation conversation = Conversation.start(tenantId, callerId);
        UUID conversationId = conversation.getId();

        NLUResult nluResult = NLUResult.of(
                Intent.of(IntentType.GOODBYE),
                Collections.emptyMap(),
                Confidence.of(0.95)
        );

        OrchestrationResult orchestrationResult = OrchestrationResult.endConversation("Goodbye!");

        when(cache.get(tenantId, conversationId)).thenReturn(Optional.empty());
        when(repository.findByIdAndTenantId(conversationId, tenantId)).thenReturn(Optional.of(conversation));
        when(nlu.analyze(any(), any(), any(TenantId.class))).thenReturn(Result.success(nluResult));
        when(orchestrator.processUtterance(any(), any(), any())).thenReturn(Result.success(orchestrationResult));
        when(actionOrchestrationService.requiresActionExecution(any())).thenReturn(false);
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.processUtteranceWithOrchestration(tenantId, conversationId, "Bye");

        verify(cache).evict(tenantId, conversationId);
        verify(cache, never()).put(eq(tenantId), any());
    }
}
