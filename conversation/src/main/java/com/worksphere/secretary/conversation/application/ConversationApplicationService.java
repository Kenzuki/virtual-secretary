package com.worksphere.secretary.conversation.application;

import com.worksphere.secretary.booking.infrastructure.eventstore.DomainEventStore;
import com.worksphere.secretary.booking.infrastructure.outbox.OutboxPublisher;
import com.worksphere.secretary.conversation.application.dto.ConversationResponse;
import com.worksphere.secretary.conversation.domain.model.*;
import com.worksphere.secretary.conversation.domain.service.ActionExecutionResult;
import com.worksphere.secretary.conversation.domain.service.ActionOrchestrationService;
import com.worksphere.secretary.conversation.domain.service.ConversationOrchestrator;
import com.worksphere.secretary.conversation.domain.service.OrchestrationResult;
import com.worksphere.secretary.conversation.domain.service.SlotFillingEngine;
import com.worksphere.secretary.conversation.domain.service.SlotValidator;
import com.worksphere.secretary.conversation.domain.service.nlu.NLUResult;
import com.worksphere.secretary.conversation.domain.service.nlu.NaturalLanguageUnderstanding;
import com.worksphere.secretary.conversation.infrastructure.cache.RedisConversationCache;
import com.worksphere.secretary.conversation.repository.ConversationRepository;
import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.DomainEvent;
import com.worksphere.secretary.domain.core.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Application service for conversation orchestration.
 * Coordinates between repository, cache, and domain model.
 */
@Service
public class ConversationApplicationService {

    private static final Logger logger = LoggerFactory.getLogger(ConversationApplicationService.class);

    private final ConversationRepository repository;
    private final RedisConversationCache cache;
    private final SlotValidator slotValidator;
    private final ConversationOrchestrator orchestrator;
    private final NaturalLanguageUnderstanding nlu;
    private final SlotFillingEngine slotFillingEngine;
    private final ActionOrchestrationService actionOrchestrationService;
    private final DomainEventStore eventStore;
    private final OutboxPublisher outboxPublisher;

    public ConversationApplicationService(
            ConversationRepository repository,
            RedisConversationCache cache,
            SlotValidator slotValidator,
            ConversationOrchestrator orchestrator,
            NaturalLanguageUnderstanding nlu,
            SlotFillingEngine slotFillingEngine,
            ActionOrchestrationService actionOrchestrationService,
            DomainEventStore eventStore,
            OutboxPublisher outboxPublisher
    ) {
        this.repository = repository;
        this.cache = cache;
        this.slotValidator = slotValidator;
        this.orchestrator = orchestrator;
        this.nlu = nlu;
        this.slotFillingEngine = slotFillingEngine;
        this.actionOrchestrationService = actionOrchestrationService;
        this.eventStore = eventStore;
        this.outboxPublisher = outboxPublisher;
    }

    /**
     * Starts a new conversation.
     *
     * @param tenantId the tenant identifier
     * @param callerId the caller's phone number
     * @return the newly created conversation
     */
    @Transactional
    public Conversation startConversation(UUID tenantId, CallerId callerId) {
        logger.info("Starting new conversation for tenant {} from caller {}", tenantId, callerId.masked());

        Conversation conversation = Conversation.start(tenantId, callerId);

        // Save to database
        conversation = repository.save(conversation);
        logger.debug("Saved conversation {} to database", conversation.getId());

        // Cache for fast access
        updateCacheAfterSave(tenantId, conversation);

        // Store and publish domain events
        List<DomainEvent> events = conversation.getDomainEvents();
        if (!events.isEmpty()) {
            eventStore.storeAll(events, "Conversation", conversation.getId().toString(), tenantId.toString());
            outboxPublisher.publishAll(events, "Conversation", conversation.getId().toString(), tenantId.toString());
            logger.debug("Stored and published {} domain events for conversation {}", events.size(), conversation.getId());
            conversation.clearDomainEvents();
        }

        logger.info("Started conversation {} for tenant {}", conversation.getId(), tenantId);
        return conversation;
    }

    /**
     * Transitions a conversation to a new state.
     *
     * @param tenantId the tenant identifier
     * @param conversationId the conversation identifier
     * @param newState the target state
     * @return Result with the updated conversation if successful
     */
    @Transactional
    public Result<Conversation> transitionState(UUID tenantId, UUID conversationId, ConversationState newState) {
        logger.info("Transitioning conversation {} of tenant {} to state {}", conversationId, tenantId, newState);

        // Cache-first read with fallback to repository
        Optional<Conversation> cached = cache.get(tenantId, conversationId);
        Conversation conversation = cached.orElseGet(() -> {
            logger.debug("Cache miss, loading conversation {} from repository", conversationId);
            return repository.findByIdAndTenantId(conversationId, tenantId)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Conversation " + conversationId + " not found for tenant " + tenantId));
        });

        // Attempt state transition
        Result<Conversation> result = conversation.transitionTo(newState);

        if (result.isFailure()) {
            logger.warn("Failed to transition conversation {}: {}", conversationId, result.getError().orElse("Unknown error"));
            return result;
        }

        // Save to database
        conversation = repository.save(conversation);
        logger.debug("Saved conversation {} state transition to database", conversationId);

        // Update cache (or evict if ended)
        updateCacheAfterSave(tenantId, conversation);

        // Store and publish domain events
        List<DomainEvent> events = conversation.getDomainEvents();
        if (!events.isEmpty()) {
            eventStore.storeAll(events, "Conversation", conversationId.toString(), tenantId.toString());
            outboxPublisher.publishAll(events, "Conversation", conversationId.toString(), tenantId.toString());
            logger.debug("Stored and published {} domain events for conversation {}", events.size(), conversationId);
            conversation.clearDomainEvents();
        }

        logger.info("Transitioned conversation {} to state {}", conversationId, newState);
        return Result.success(conversation);
    }

    /**
     * Retrieves a conversation by ID.
     *
     * @param tenantId the tenant identifier
     * @param conversationId the conversation identifier
     * @return Optional containing the conversation if found
     */
    @Transactional(readOnly = true)
    public Optional<Conversation> getConversation(UUID tenantId, UUID conversationId) {
        // Cache-first read with fallback to repository
        Optional<Conversation> cached = cache.get(tenantId, conversationId);

        if (cached.isPresent()) {
            return cached;
        }

        Optional<Conversation> conversation = repository.findByIdAndTenantId(conversationId, tenantId);

        // Cache if found and still active
        conversation.ifPresent(c -> {
            if (c.isActive()) {
                cache.put(tenantId, c);
            }
        });

        return conversation;
    }

    /**
     * Ends a conversation by transitioning to GOODBYE state.
     *
     * @param tenantId the tenant identifier
     * @param conversationId the conversation identifier
     * @return Result with the ended conversation if successful
     */
    @Transactional
    public Result<Conversation> endConversation(UUID tenantId, UUID conversationId) {
        logger.info("Ending conversation {} for tenant {}", conversationId, tenantId);
        return transitionState(tenantId, conversationId, ConversationState.GOODBYE);
    }

    /**
     * Retrieves active conversations for a tenant, paginated.
     * Turns are pre-loaded via JOIN FETCH to avoid N+1 queries.
     *
     * @param tenantId the tenant identifier
     * @param pageable pagination parameters (use e.g. {@code PageRequest.of(0, 50)})
     * @return page of active conversations
     */
    @Transactional(readOnly = true)
    public Page<Conversation> getActiveConversations(UUID tenantId, Pageable pageable) {
        logger.debug("Fetching active conversations for tenant {}, page {}", tenantId, pageable);
        return repository.findActiveConversations(tenantId, pageable);
    }

    /**
     * Counts active conversations for a tenant.
     *
     * @param tenantId the tenant identifier
     * @return count of active conversations
     */
    @Transactional(readOnly = true)
    public long countActiveConversations(UUID tenantId) {
        return repository.countActiveConversations(tenantId);
    }

    /**
     * Processes a user utterance by adding a user turn to the conversation.
     * Merges extracted slots and updates the conversation state if needed.
     *
     * @param tenantId the tenant identifier
     * @param conversationId the conversation identifier
     * @param transcript the user's utterance
     * @param intent the detected intent
     * @param extractedSlots the slots extracted from this turn
     * @param confidence the intent confidence
     * @return Result with the updated conversation if successful
     */
    @Transactional
    public Result<Conversation> processUserUtterance(
            UUID tenantId,
            UUID conversationId,
            String transcript,
            Intent intent,
            Map<String, String> extractedSlots,
            Confidence confidence
    ) {
        logger.info("Processing user utterance for conversation {} of tenant {}", conversationId, tenantId);

        // Load conversation from cache or repository
        Optional<Conversation> cached = cache.get(tenantId, conversationId);
        Conversation conversation = cached.orElseGet(() -> {
            logger.debug("Cache miss, loading conversation {} from repository", conversationId);
            return repository.findByIdAndTenantId(conversationId, tenantId)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Conversation " + conversationId + " not found for tenant " + tenantId));
        });

        // Add user turn
        Result<Conversation> result = conversation.addUserTurn(transcript, intent, extractedSlots, confidence);

        if (result.isFailure()) {
            logger.warn("Failed to add user turn to conversation {}: {}",
                    conversationId, result.getError().orElse("Unknown error"));
            return result;
        }

        // Save to database
        conversation = repository.save(conversation);
        logger.debug("Saved conversation {} with new user turn to database", conversationId);

        // Update cache
        updateCacheAfterSave(tenantId, conversation);

        // Store and publish domain events
        List<DomainEvent> events = conversation.getDomainEvents();
        if (!events.isEmpty()) {
            eventStore.storeAll(events, "Conversation", conversationId.toString(), tenantId.toString());
            outboxPublisher.publishAll(events, "Conversation", conversationId.toString(), tenantId.toString());
            logger.debug("Stored and published {} domain events for conversation {}", events.size(), conversationId);
            conversation.clearDomainEvents();
        }

        logger.info("Processed user utterance for conversation {}", conversationId);
        return Result.success(conversation);
    }

    /**
     * Adds an assistant response to the conversation.
     *
     * @param tenantId the tenant identifier
     * @param conversationId the conversation identifier
     * @param response the assistant's response
     * @return Result with the updated conversation if successful
     */
    @Transactional
    public Result<Conversation> addAssistantResponse(UUID tenantId, UUID conversationId, String response) {
        logger.info("Adding assistant response to conversation {} of tenant {}", conversationId, tenantId);

        // Load conversation from cache or repository
        Optional<Conversation> cached = cache.get(tenantId, conversationId);
        Conversation conversation = cached.orElseGet(() -> {
            logger.debug("Cache miss, loading conversation {} from repository", conversationId);
            return repository.findByIdAndTenantId(conversationId, tenantId)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Conversation " + conversationId + " not found for tenant " + tenantId));
        });

        // Add assistant turn
        Result<Conversation> result = conversation.addAssistantTurn(response);

        if (result.isFailure()) {
            logger.warn("Failed to add assistant turn to conversation {}: {}",
                    conversationId, result.getError().orElse("Unknown error"));
            return result;
        }

        // Save to database
        conversation = repository.save(conversation);
        logger.debug("Saved conversation {} with new assistant turn to database", conversationId);

        // Update cache
        updateCacheAfterSave(tenantId, conversation);

        // Store and publish domain events
        List<DomainEvent> events = conversation.getDomainEvents();
        if (!events.isEmpty()) {
            eventStore.storeAll(events, "Conversation", conversationId.toString(), tenantId.toString());
            outboxPublisher.publishAll(events, "Conversation", conversationId.toString(), tenantId.toString());
            logger.debug("Stored and published {} domain events for conversation {}", events.size(), conversationId);
            conversation.clearDomainEvents();
        }

        logger.info("Added assistant response to conversation {}", conversationId);
        return Result.success(conversation);
    }

    /**
     * Gets the conversation context for LLM processing.
     *
     * @param tenantId the tenant identifier
     * @param conversationId the conversation identifier
     * @return the conversation context with recent turns and accumulated slots
     */
    @Transactional(readOnly = true)
    public ConversationContext getConversationContext(UUID tenantId, UUID conversationId) {
        logger.debug("Getting conversation context for conversation {} of tenant {}", conversationId, tenantId);

        // Cache-first read
        Optional<Conversation> cached = cache.get(tenantId, conversationId);
        Conversation conversation = cached.orElseGet(() -> {
            logger.debug("Cache miss, loading conversation {} from repository", conversationId);
            return repository.findByIdAndTenantId(conversationId, tenantId)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Conversation " + conversationId + " not found for tenant " + tenantId));
        });

        return conversation.getContext(3);  // Last 3 turns by default
    }

    /**
     * Validates the accumulated slots for the current conversation intent.
     *
     * @param tenantId the tenant identifier
     * @param conversationId the conversation identifier
     * @return Result with validated slots or error
     */
    @Transactional(readOnly = true)
    public Result<ConversationSlot> validateSlots(UUID tenantId, UUID conversationId) {
        logger.debug("Validating slots for conversation {} of tenant {}", conversationId, tenantId);

        // Load conversation
        Optional<Conversation> cached = cache.get(tenantId, conversationId);
        Conversation conversation = cached.orElseGet(() -> {
            logger.debug("Cache miss, loading conversation {} from repository", conversationId);
            return repository.findByIdAndTenantId(conversationId, tenantId)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Conversation " + conversationId + " not found for tenant " + tenantId));
        });

        Intent currentIntent = conversation.getCurrentIntent();
        ConversationSlot accumulatedSlots = conversation.getAccumulatedSlots();

        return slotValidator.validateSlots(tenantId, currentIntent, accumulatedSlots);
    }

    /**
     * Processes a user utterance with full orchestration flow.
     * <p>
     * This method:
     * 1. Analyzes the utterance with NLU
     * 2. Orchestrates the conversation flow
     * 3. Adds user and assistant turns
     * 4. Transitions state as needed
     * 5. Persists and caches the conversation
     *
     * @param tenantId the tenant identifier
     * @param conversationId the conversation identifier
     * @param transcript the user's utterance
     * @return Result with ConversationResponse or error
     */
    @Transactional
    public Result<ConversationResponse> processUtteranceWithOrchestration(
            UUID tenantId,
            UUID conversationId,
            String transcript
    ) {
        logger.info("Processing utterance with orchestration for conversation {} of tenant {}",
                conversationId, tenantId);

        // 1. Load conversation (cache-first)
        Optional<Conversation> cached = cache.get(tenantId, conversationId);
        Conversation conversation = cached.orElseGet(() -> {
            logger.debug("Cache miss, loading conversation {} from repository", conversationId);
            return repository.findByIdAndTenantId(conversationId, tenantId)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Conversation " + conversationId + " not found for tenant " + tenantId));
        });

        // 2. Analyze utterance with NLU
        Result<NLUResult> nluResult = nlu.analyze(
                transcript,
                conversation.getContext(3),
                TenantId.of(tenantId)
        );

        if (nluResult.isFailure()) {
            logger.error("NLU analysis failed: {}", nluResult.getError().orElse("Unknown error"));
            return Result.failure("Failed to analyze utterance: " + nluResult.getError().orElse("Unknown error"));
        }

        NLUResult nlu = nluResult.getValue().orElseThrow();

        // 3. Orchestrate conversation flow
        Result<OrchestrationResult> orchestrationResult = orchestrator.processUtterance(
                conversation,
                transcript,
                nlu
        );

        if (orchestrationResult.isFailure()) {
            logger.error("Orchestration failed: {}", orchestrationResult.getError().orElse("Unknown error"));
            return Result.failure("Failed to orchestrate conversation: " +
                    orchestrationResult.getError().orElse("Unknown error"));
        }

        OrchestrationResult result = orchestrationResult.getValue().orElseThrow();

        // 4. Add user turn to conversation
        Result<Conversation> userTurnResult = conversation.addUserTurn(
                transcript,
                nlu.intent(),
                nlu.extractedSlots(),
                nlu.confidence()
        );

        if (userTurnResult.isFailure()) {
            logger.error("Failed to add user turn: {}", userTurnResult.getError().orElse("Unknown error"));
            return Result.failure("Failed to add user turn: " + userTurnResult.getError().orElse("Unknown error"));
        }

        // 5. Execute action if required by orchestration decision
        String responseText = result.responseText();

        if (actionOrchestrationService.requiresActionExecution(result.action())) {
            logger.info("Orchestration decided to execute action: {}", result.action());

            Result<ActionExecutionResult> actionResult = actionOrchestrationService.executeActionIfNeeded(
                result.action(),
                conversation,
                TenantId.of(tenantId)
            );

            if (actionResult.isFailure()) {
                responseText = "I encountered an error: " + actionResult.getError().orElse("Unknown");
            } else {
                ActionExecutionResult execResult = actionResult.getValue().orElseThrow();

                if (execResult.wasExecuted() && !execResult.wasSuccessful()) {
                    // Keep the LLM-generated response when the action fails but the LLM already
                    // provided a valid suggested response (e.g. LOOKUP_FAQ found nothing, but the
                    // LLM still answered the greeting). Only fall back to the action error message
                    // when there is no LLM response to use.
                    if (responseText == null || responseText.isBlank()) {
                        responseText = execResult.errorMessage() != null
                            ? execResult.errorMessage()
                            : "I couldn't complete that action. Please try again.";
                    }
                } else if (execResult.wasExecuted()) {
                    responseText = enhanceResponseWithActionResult(result.responseText(), execResult);
                }
            }
        }

        // 6. Add assistant response
        Result<Conversation> assistantTurnResult = conversation.addAssistantTurn(responseText);

        if (assistantTurnResult.isFailure()) {
            logger.error("Failed to add assistant turn: {}",
                    assistantTurnResult.getError().orElse("Unknown error"));
            return Result.failure("Failed to add assistant turn: " +
                    assistantTurnResult.getError().orElse("Unknown error"));
        }

        // 7. Transition state if suggested
        if (result.suggestedState() != null) {
            Result<Conversation> transitionResult = conversation.transitionTo(result.suggestedState());

            if (transitionResult.isFailure()) {
                logger.warn("Failed to transition state: {}", transitionResult.getError().orElse("Unknown error"));
                // Continue anyway - state transition failure is not critical
            }
        }

        // 8. Persist to database and cache
        conversation = repository.save(conversation);
        logger.debug("Saved conversation {} with orchestration results to database", conversationId);

        updateCacheAfterSave(tenantId, conversation);

        // 9. Store and publish domain events
        List<DomainEvent> events = conversation.getDomainEvents();
        if (!events.isEmpty()) {
            eventStore.storeAll(events, "Conversation", conversationId.toString(), tenantId.toString());
            outboxPublisher.publishAll(events, "Conversation", conversationId.toString(), tenantId.toString());
            logger.debug("Stored and published {} domain events for conversation {}", events.size(), conversationId);
            conversation.clearDomainEvents();
        }

        // 10. Calculate completion percentage
        double completionPercentage = 0.0;
        Intent currentIntent = conversation.getCurrentIntent();
        if (currentIntent != null && currentIntent.requiresSlotFilling()) {
            completionPercentage = slotFillingEngine.calculateCompletionPercentage(
                    currentIntent,
                    conversation.getAccumulatedSlots()
            );
        }

        // 11. Build and return response
        ConversationResponse response = ConversationResponse.of(
                conversation.getId(),
                responseText,
                result.action(),
                conversation.getState(),
                result.requiresClarification(),
                conversation.getAccumulatedSlots().asMap(),
                completionPercentage
        );

        logger.info("Processed utterance with orchestration for conversation {}", conversationId);
        return Result.success(response);
    }

    private void updateCacheAfterSave(UUID tenantId, Conversation conversation) {
        // Always evict: the entity's @Version is incremented by JPA at flush time (transaction
        // commit), so any in-transaction cache.put() stores a stale version that causes
        // ObjectOptimisticLockingFailureException on the next write. By evicting unconditionally,
        // the next read fetches the committed entity from DB with the correct version.
        cache.evict(tenantId, conversation.getId());
        logger.debug("Evicted conversation {} from cache after save", conversation.getId());
    }

    /**
     * Enhances the base response with action execution results.
     * <p>
     * This method adds context-specific information from action results
     * to make responses more informative and user-friendly.
     *
     * @param baseResponse the base response from orchestration
     * @param execResult the action execution result
     * @return enhanced response text
     */
    private String enhanceResponseWithActionResult(String baseResponse, ActionExecutionResult execResult) {
        if (execResult.actionResult() == null) {
            return baseResponse;
        }

        Map<String, Object> metadata = execResult.actionResult().getMetadata();

        return switch (execResult.actionName()) {
            case "CREATE_BOOKING" -> {
                Object appointmentId = metadata.get("appointmentId");
                Object scheduledAt = metadata.get("scheduledAt");
                yield baseResponse + " Your booking has been confirmed" +
                    (appointmentId != null ? " (ID: " + appointmentId + ")" : "") +
                    (scheduledAt != null ? " for " + scheduledAt : "") + ".";
            }
            case "LOOKUP_FAQ" ->
                execResult.actionResult().getData()
                    .map(Object::toString)
                    .orElse(baseResponse);
            case "TRANSFER_HUMAN" ->
                "Please hold while I transfer you to one of our team members.";
            default -> baseResponse;
        };
    }
}
