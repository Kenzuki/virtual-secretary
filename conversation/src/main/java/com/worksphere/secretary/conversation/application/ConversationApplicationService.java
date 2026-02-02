package com.worksphere.secretary.conversation.application;

import com.worksphere.secretary.conversation.domain.model.CallerId;
import com.worksphere.secretary.conversation.domain.model.Conversation;
import com.worksphere.secretary.conversation.domain.model.ConversationState;
import com.worksphere.secretary.conversation.infrastructure.cache.RedisConversationCache;
import com.worksphere.secretary.conversation.repository.ConversationRepository;
import com.worksphere.secretary.domain.core.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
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

    public ConversationApplicationService(ConversationRepository repository, RedisConversationCache cache) {
        this.repository = repository;
        this.cache = cache;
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
}
