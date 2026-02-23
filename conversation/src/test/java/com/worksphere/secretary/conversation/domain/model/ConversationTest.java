package com.worksphere.secretary.conversation.domain.model;

import com.worksphere.secretary.conversation.domain.event.ConversationEnded;
import com.worksphere.secretary.conversation.domain.event.StateTransitioned;
import com.worksphere.secretary.conversation.domain.event.TurnAdded;
import com.worksphere.secretary.domain.core.DomainEvent;
import com.worksphere.secretary.domain.core.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ConversationTest {

    private UUID tenantId;
    private CallerId callerId;

    @BeforeEach
    void setUp() {
        tenantId = UUID.randomUUID();
        callerId = CallerId.of("+48123456789");
    }

    @Test
    void shouldStartConversationInGreetingState() {
        Conversation conversation = Conversation.start(tenantId, callerId);

        assertThat(conversation).isNotNull();
        assertThat(conversation.getId()).isNotNull();
        assertThat(conversation.getTenantId()).isEqualTo(tenantId);
        assertThat(conversation.getCallerId()).isEqualTo(callerId);
        assertThat(conversation.getState()).isEqualTo(ConversationState.GREETING);
        assertThat(conversation.getCreatedAt()).isNotNull();
        assertThat(conversation.getUpdatedAt()).isNotNull();
        assertThat(conversation.getEndedAt()).isNull();
        assertThat(conversation.isActive()).isTrue();
    }

    @Test
    void shouldRegisterConversationStartedEvent() {
        Conversation conversation = Conversation.start(tenantId, callerId);

        List<DomainEvent> events = conversation.getDomainEvents();
        assertThat(events).hasSize(1);
        assertThat(events.getFirst()).isInstanceOf(com.worksphere.secretary.conversation.domain.event.ConversationStarted.class);
    }

    @Test
    void shouldRejectNullTenantId() {
        assertThatThrownBy(() -> Conversation.start(null, callerId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Tenant ID cannot be null");
    }

    @Test
    void shouldRejectNullCallerId() {
        assertThatThrownBy(() -> Conversation.start(tenantId, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Caller ID cannot be null");
    }

    @Test
    void shouldTransitionToValidState() {
        Conversation conversation = Conversation.start(tenantId, callerId);
        conversation.clearDomainEvents();

        Result<Conversation> result = conversation.transitionTo(ConversationState.INFO_QUERY);

        assertThat(result.isSuccess()).isTrue();
        assertThat(conversation.getState()).isEqualTo(ConversationState.INFO_QUERY);
        assertThat(conversation.getUpdatedAt()).isNotNull();
        assertThat(conversation.getEndedAt()).isNull();
    }

    @Test
    void shouldRegisterStateTransitionedEvent() {
        Conversation conversation = Conversation.start(tenantId, callerId);
        conversation.clearDomainEvents();

        conversation.transitionTo(ConversationState.INFO_QUERY);

        List<DomainEvent> events = conversation.getDomainEvents();
        assertThat(events).hasSize(1);
        assertThat(events.getFirst()).isInstanceOf(StateTransitioned.class);
    }

    @Test
    void shouldRejectInvalidTransition() {
        Conversation conversation = Conversation.start(tenantId, callerId);

        Result<Conversation> result = conversation.transitionTo(ConversationState.CONFIRMATION);

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent();
        assertThat(result.getError().get()).contains("Invalid transition");
        assertThat(conversation.getState()).isEqualTo(ConversationState.GREETING);
    }

    @Test
    void shouldRejectTransitionFromTerminalState() {
        Conversation conversation = Conversation.start(tenantId, callerId);
        conversation.transitionTo(ConversationState.GOODBYE);
        conversation.clearDomainEvents();

        Result<Conversation> result = conversation.transitionTo(ConversationState.GREETING);

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent();
        assertThat(result.getError().get()).contains("Cannot transition from terminal state");
        assertThat(conversation.getState()).isEqualTo(ConversationState.GOODBYE);
    }

    @Test
    void shouldRejectNullTargetState() {
        Conversation conversation = Conversation.start(tenantId, callerId);

        Result<Conversation> result = conversation.transitionTo(null);

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent();
        assertThat(result.getError().get()).contains("Target state cannot be null");
    }

    @Test
    void shouldSetEndedAtWhenTransitioningToGoodbye() {
        Conversation conversation = Conversation.start(tenantId, callerId);

        Result<Conversation> result = conversation.transitionTo(ConversationState.GOODBYE);

        assertThat(result.isSuccess()).isTrue();
        assertThat(conversation.getState()).isEqualTo(ConversationState.GOODBYE);
        assertThat(conversation.getEndedAt()).isNotNull();
        assertThat(conversation.isActive()).isFalse();
    }

    @Test
    void shouldRegisterConversationEndedEventWhenTransitioningToGoodbye() {
        Conversation conversation = Conversation.start(tenantId, callerId);
        conversation.clearDomainEvents();

        conversation.transitionTo(ConversationState.GOODBYE);

        List<DomainEvent> events = conversation.getDomainEvents();
        assertThat(events).hasSize(2); // StateTransitioned + ConversationEnded
        assertThat(events.get(0)).isInstanceOf(StateTransitioned.class);
        assertThat(events.get(1)).isInstanceOf(ConversationEnded.class);
    }

    @Test
    void shouldEndConversationUsingShortcutMethod() {
        Conversation conversation = Conversation.start(tenantId, callerId);

        Result<Conversation> result = conversation.end();

        assertThat(result.isSuccess()).isTrue();
        assertThat(conversation.getState()).isEqualTo(ConversationState.GOODBYE);
        assertThat(conversation.getEndedAt()).isNotNull();
        assertThat(conversation.isActive()).isFalse();
    }

    @Test
    void shouldFollowCompleteConversationLifecycle() {
        Conversation conversation = Conversation.start(tenantId, callerId);
        assertThat(conversation.getState()).isEqualTo(ConversationState.GREETING);

        conversation.transitionTo(ConversationState.INFO_QUERY);
        assertThat(conversation.getState()).isEqualTo(ConversationState.INFO_QUERY);

        conversation.transitionTo(ConversationState.SLOT_FILLING);
        assertThat(conversation.getState()).isEqualTo(ConversationState.SLOT_FILLING);

        conversation.transitionTo(ConversationState.CONFIRMATION);
        assertThat(conversation.getState()).isEqualTo(ConversationState.CONFIRMATION);

        Result<Conversation> result = conversation.end();
        assertThat(result.isSuccess()).isTrue();
        assertThat(conversation.getState()).isEqualTo(ConversationState.GOODBYE);
        assertThat(conversation.isActive()).isFalse();
    }

    @Test
    void shouldAllowTransitionBackToSlotFillingFromConfirmation() {
        Conversation conversation = Conversation.start(tenantId, callerId);
        conversation.transitionTo(ConversationState.SLOT_FILLING);
        conversation.transitionTo(ConversationState.CONFIRMATION);

        Result<Conversation> result = conversation.transitionTo(ConversationState.SLOT_FILLING);

        assertThat(result.isSuccess()).isTrue();
        assertThat(conversation.getState()).isEqualTo(ConversationState.SLOT_FILLING);
    }

    @Test
    void shouldAllowEscalationFromAnyState() {
        Conversation conversation = Conversation.start(tenantId, callerId);

        Result<Conversation> result = conversation.transitionTo(ConversationState.ESCALATION);
        assertThat(result.isSuccess()).isTrue();
        assertThat(conversation.getState()).isEqualTo(ConversationState.ESCALATION);

        // From escalation, only GOODBYE is allowed
        Result<Conversation> endResult = conversation.end();
        assertThat(endResult.isSuccess()).isTrue();
        assertThat(conversation.getState()).isEqualTo(ConversationState.GOODBYE);
    }

    // Turn Management Tests

    @Test
    void shouldAddUserTurn() {
        Conversation conversation = Conversation.start(tenantId, callerId);
        Intent intent = Intent.of(IntentType.BOOK_APPOINTMENT);
        Map<String, String> slots = Map.of("service_type", "haircut");
        Confidence confidence = Confidence.of(0.85);

        Result<Conversation> result = conversation.addUserTurn("I want a haircut", intent, slots, confidence);

        assertThat(result.isSuccess()).isTrue();
        assertThat(conversation.getTurnCount()).isEqualTo(1);
        assertThat(conversation.getCurrentIntent()).isEqualTo(intent);
        assertThat(conversation.getAccumulatedSlots().get("service_type")).hasValue("haircut");
    }

    @Test
    void shouldAddAssistantTurn() {
        Conversation conversation = Conversation.start(tenantId, callerId);

        Result<Conversation> result = conversation.addAssistantTurn("Hello! How can I help you?");

        assertThat(result.isSuccess()).isTrue();
        assertThat(conversation.getTurnCount()).isEqualTo(1);
        List<Turn> turns = conversation.getTurns();
        assertThat(turns.getFirst().getRole()).isEqualTo(TurnRole.ASSISTANT);
        assertThat(turns.getFirst().getContent()).isEqualTo("Hello! How can I help you?");
    }

    @Test
    void shouldAccumulateSlotsAcrossMultipleTurns() {
        Conversation conversation = Conversation.start(tenantId, callerId);

        conversation.addUserTurn("My name is Jan", Intent.of(IntentType.BOOK_APPOINTMENT),
                Map.of("customer_name", "Jan"), Confidence.high());

        conversation.addUserTurn("I want a haircut tomorrow", Intent.of(IntentType.BOOK_APPOINTMENT),
                Map.of("service_type", "haircut", "preferred_date", "2026-02-03"), Confidence.high());

        ConversationSlot slots = conversation.getAccumulatedSlots();
        assertThat(slots.get("customer_name")).hasValue("Jan");
        assertThat(slots.get("service_type")).hasValue("haircut");
        assertThat(slots.get("preferred_date")).hasValue("2026-02-03");
    }

    @Test
    void shouldOverwriteSlotsWithLatestValues() {
        Conversation conversation = Conversation.start(tenantId, callerId);

        conversation.addUserTurn("I want a haircut", Intent.of(IntentType.BOOK_APPOINTMENT),
                Map.of("service_type", "haircut"), Confidence.high());

        conversation.addUserTurn("Actually, a massage", Intent.of(IntentType.BOOK_APPOINTMENT),
                Map.of("service_type", "massage"), Confidence.high());

        ConversationSlot slots = conversation.getAccumulatedSlots();
        assertThat(slots.get("service_type")).hasValue("massage");
    }

    @Test
    void shouldGetRecentTurns() {
        Conversation conversation = Conversation.start(tenantId, callerId);

        conversation.addUserTurn("Hello", Intent.of(IntentType.GREETING), Map.of(), Confidence.high());
        conversation.addAssistantTurn("Hi there!");
        conversation.addUserTurn("I want to book", Intent.of(IntentType.BOOK_APPOINTMENT), Map.of(), Confidence.high());
        conversation.addAssistantTurn("Sure, what service?");
        conversation.addUserTurn("Haircut", Intent.of(IntentType.BOOK_APPOINTMENT),
                Map.of("service_type", "haircut"), Confidence.high());

        List<Turn> recent = conversation.getRecentTurns(3);

        assertThat(recent).hasSize(3);
        assertThat(recent.get(0).getContent()).isEqualTo("I want to book");
        assertThat(recent.get(1).getContent()).isEqualTo("Sure, what service?");
        assertThat(recent.get(2).getContent()).isEqualTo("Haircut");
    }

    @Test
    void shouldGetConversationContext() {
        Conversation conversation = Conversation.start(tenantId, callerId);

        conversation.addUserTurn("I want a haircut", Intent.of(IntentType.BOOK_APPOINTMENT),
                Map.of("service_type", "haircut"), Confidence.high());
        conversation.addAssistantTurn("When would you like to book?");
        conversation.addUserTurn("Tomorrow at 2pm", Intent.of(IntentType.BOOK_APPOINTMENT),
                Map.of("preferred_date", "2026-02-03", "preferred_time", "14:00"), Confidence.high());

        ConversationContext context = conversation.getContext(3);

        assertThat(context.getTurnCount()).isEqualTo(3);
        assertThat(context.getCurrentIntent().getType()).isEqualTo(IntentType.BOOK_APPOINTMENT);
        assertThat(context.getAccumulatedSlots().get("service_type")).hasValue("haircut");
        assertThat(context.getAccumulatedSlots().get("preferred_date")).hasValue("2026-02-03");
    }

    @Test
    void shouldRejectBlankUserTurn() {
        Conversation conversation = Conversation.start(tenantId, callerId);

        Result<Conversation> result = conversation.addUserTurn("", Intent.of(IntentType.GREETING),
                Map.of(), Confidence.high());

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError().orElse("")).contains("cannot be null or blank");
    }

    @Test
    void shouldRejectBlankAssistantTurn() {
        Conversation conversation = Conversation.start(tenantId, callerId);

        Result<Conversation> result = conversation.addAssistantTurn("");

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError().orElse("")).contains("cannot be null or blank");
    }

    @Test
    void shouldRejectTurnsOnInactiveConversation() {
        Conversation conversation = Conversation.start(tenantId, callerId);
        conversation.end();

        Result<Conversation> userResult = conversation.addUserTurn("Hello", Intent.of(IntentType.GREETING),
                Map.of(), Confidence.high());
        Result<Conversation> assistantResult = conversation.addAssistantTurn("Hi");

        assertThat(userResult.isFailure()).isTrue();
        assertThat(userResult.getError().orElse("")).contains("inactive conversation");
        assertThat(assistantResult.isFailure()).isTrue();
        assertThat(assistantResult.getError().orElse("")).contains("inactive conversation");
    }

    @Test
    void shouldRegisterTurnAddedEvent() {
        Conversation conversation = Conversation.start(tenantId, callerId);
        conversation.clearDomainEvents();

        conversation.addUserTurn("Hello", Intent.of(IntentType.GREETING), Map.of(), Confidence.high());

        List<DomainEvent> events = conversation.getDomainEvents();
        assertThat(events).hasSize(1);
        assertThat(events.getFirst()).isInstanceOf(TurnAdded.class);
    }

    @Test
    void shouldMaintainTurnSequenceNumbers() {
        Conversation conversation = Conversation.start(tenantId, callerId);

        conversation.addUserTurn("Turn 1", Intent.of(IntentType.GREETING), Map.of(), Confidence.high());
        conversation.addAssistantTurn("Turn 2");
        conversation.addUserTurn("Turn 3", Intent.of(IntentType.INFO_QUERY), Map.of(), Confidence.high());

        List<Turn> turns = conversation.getTurns();
        assertThat(turns.get(0).getSequenceNumber()).isEqualTo(0);
        assertThat(turns.get(1).getSequenceNumber()).isEqualTo(1);
        assertThat(turns.get(2).getSequenceNumber()).isEqualTo(2);
    }

    @Test
    void shouldNotProduceDuplicateSequenceNumbersUnderConcurrency() throws Exception {
        Conversation conversation = Conversation.start(tenantId, callerId);
        Intent intent = Intent.of(IntentType.GREETING);
        Confidence confidence = Confidence.high();
        int threads = 10;

        try (ExecutorService executor = Executors.newFixedThreadPool(threads)) {
            List<Future<?>> futures = new ArrayList<>();

            for (int i = 0; i < threads; i++) {
                futures.add(executor.submit(() ->
                        conversation.addUserTurn("test", intent, Map.of(), confidence)
                ));
            }
            executor.awaitTermination(5, TimeUnit.SECONDS);

            List<Integer> sequences = conversation.getTurns().stream()
                    .map(Turn::getSequenceNumber)
                    .sorted()
                    .toList();
            List<Integer> expected = IntStream.range(0, threads).boxed().toList();
            assertThat(sequences).isEqualTo(expected);
        }
    }
}
