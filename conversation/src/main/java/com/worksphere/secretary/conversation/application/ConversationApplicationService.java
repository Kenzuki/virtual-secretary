package com.worksphere.secretary.conversation.application;

import com.worksphere.secretary.conversation.application.dto.ConversationResponse;
import com.worksphere.secretary.conversation.domain.model.*;
import com.worksphere.secretary.conversation.domain.service.ConversationOrchestrator;
import com.worksphere.secretary.conversation.domain.service.OrchestrationResult;
import com.worksphere.secretary.conversation.domain.service.SlotFillingEngine;
import com.worksphere.secretary.conversation.domain.service.SlotValidator;
import com.worksphere.secretary.conversation.domain.service.nlu.NLUResult;
import com.worksphere.secretary.conversation.domain.service.nlu.NaturalLanguageUnderstanding;
import com.worksphere.secretary.conversation.infrastructure.cache.RedisConversationCache;
import com.worksphere.secretary.conversation.repository.ConversationRepository;
import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Application service for conversation orchestration.
 * Coordinates between repository, cache, and domain model.
 * <p>
 * TODO (Stage 5.2): Add DomainEventStore integration
 * TODO (Stage 5.2): Add OutboxPublisher for event publishing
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

    public ConversationApplicationService(
            ConversationRepository repository,
            RedisConversationCache cache,
            SlotValidator slotValidator,
            ConversationOrchestrator orchestrator,
            NaturalLanguageUnderstanding nlu,
            SlotFillingEngine slotFillingEngine
    ) {
        this.repository = repository;
        this.cache = cache;
        this.slotValidator = slotValidator;
        this.orchestrator = orchestrator;
        this.nlu = nlu;
        this.slotFillingEngine = slotFillingEngine;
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
        logger.info("Starting new conversation for tenant {} from caller {}", tenantId, callerId);

        Conversation conversation = Conversation.start(tenantId, callerId);

        // Save to database
        conversation = repository.save(conversation);
        logger.debug("Saved conversation {} to database", conversation.getId());

        // Cache for fast access
        cache.put(tenantId, conversation);

        // TODO (Stage 5.2): Store and publish domain events
        // List<DomainEvent> events = conversation.getDomainEvents();
        // eventStore.storeAll(events, conversation.getId(), tenantId);
        // outboxPublisher.publishAll(events, tenantId);
        conversation.clearDomainEvents();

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
        if (conversation.getState().isTerminal()) {
            cache.evict(tenantId, conversationId);
            logger.debug("Evicted ended conversation {} from cache", conversationId);
        } else {
            cache.put(tenantId, conversation);
        }

        // TODO (Stage 5.2): Store and publish domain events
        // List<DomainEvent> events = conversation.getDomainEvents();
        // eventStore.storeAll(events, conversationId, tenantId);
        // outboxPublisher.publishAll(events, tenantId);
        conversation.clearDomainEvents();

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
     * Retrieves all active conversations for a tenant.
     *
     * @param tenantId the tenant identifier
     * @return list of active conversations
     */
    @Transactional(readOnly = true)
    public List<Conversation> getActiveConversations(UUID tenantId) {
        logger.debug("Fetching active conversations for tenant {}", tenantId);
        return repository.findActiveConversations(tenantId);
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
        cache.put(tenantId, conversation);

        // Clear domain events (TODO: publish them)
        conversation.clearDomainEvents();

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
        cache.put(tenantId, conversation);

        // Clear domain events (TODO: publish them)
        conversation.clearDomainEvents();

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

        // 5. Add assistant response
        Result<Conversation> assistantTurnResult = conversation.addAssistantTurn(result.responseText());

        if (assistantTurnResult.isFailure()) {
            logger.error("Failed to add assistant turn: {}",
                    assistantTurnResult.getError().orElse("Unknown error"));
            return Result.failure("Failed to add assistant turn: " +
                    assistantTurnResult.getError().orElse("Unknown error"));
        }

        // 6. Transition state if suggested
        if (result.suggestedState() != null) {
            Result<Conversation> transitionResult = conversation.transitionTo(result.suggestedState());

            if (transitionResult.isFailure()) {
                logger.warn("Failed to transition state: {}", transitionResult.getError().orElse("Unknown error"));
                // Continue anyway - state transition failure is not critical
            }
        }

        // 7. Persist to database and cache
        conversation = repository.save(conversation);
        logger.debug("Saved conversation {} with orchestration results to database", conversationId);

        if (conversation.getState().isTerminal()) {
            cache.evict(tenantId, conversationId);
            logger.debug("Evicted ended conversation {} from cache", conversationId);
        } else {
            cache.put(tenantId, conversation);
        }

        // Clear domain events (TODO: publish them in Stage 5.2)
        conversation.clearDomainEvents();

        // 8. Calculate completion percentage
        double completionPercentage = 0.0;
        Intent currentIntent = conversation.getCurrentIntent();
        if (currentIntent != null && currentIntent.requiresSlotFilling()) {
            completionPercentage = slotFillingEngine.calculateCompletionPercentage(
                    currentIntent,
                    conversation.getAccumulatedSlots()
            );
        }

        // 9. Build and return response
        ConversationResponse response = ConversationResponse.of(
                conversation.getId(),
                result.responseText(),
                result.action(),
                conversation.getState(),
                result.requiresClarification(),
                conversation.getAccumulatedSlots().asMap(),
                completionPercentage
        );

        logger.info("Processed utterance with orchestration for conversation {}", conversationId);
        return Result.success(response);
    }
}
