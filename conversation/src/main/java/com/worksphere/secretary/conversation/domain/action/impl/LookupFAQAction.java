package com.worksphere.secretary.conversation.domain.action.impl;

import com.worksphere.secretary.conversation.config.ConversationMessageProperties;
import com.worksphere.secretary.conversation.domain.action.Action;
import com.worksphere.secretary.conversation.domain.action.ActionContext;
import com.worksphere.secretary.conversation.domain.action.ActionResult;
import com.worksphere.secretary.conversation.domain.model.Turn;
import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.knowledge.domain.Embedding;
import com.worksphere.secretary.knowledge.domain.EmbeddingService;
import com.worksphere.secretary.knowledge.domain.EmbeddingType;
import com.worksphere.secretary.knowledge.domain.KnowledgeEntry;
import com.worksphere.secretary.knowledge.domain.KnowledgeSearchService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestClientException;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static com.worksphere.secretary.conversation.domain.model.TurnRole.USER;

/**
 * Action for looking up frequently asked questions from the knowledge base.
 * <p>
 * This action searches the knowledge base for relevant information
 * to answer the user's question. It uses semantic search (vector embeddings)
 * as the primary method, with fallback to text search if embeddings fail.
 * <p>
 * Search strategy:
 * <ol>
 * <li>Generate embedding for user query</li>
 * <li>Perform semantic search using vector similarity</li>
 * <li>If semantic search fails or returns no results, fallback to text search</li>
 * </ol>
 * <p>
 * The action returns the most relevant answer found, or a failure
 * if no relevant information is available.
 */
public class LookupFAQAction implements Action<String> {

    private static final Logger logger = LoggerFactory.getLogger(LookupFAQAction.class);
    private static final String ACTION_NAME = "LOOKUP_FAQ";

    private static final int MAX_RESULTS = 5;
    private static final double MIN_SIMILARITY_THRESHOLD = 0.6;

    private final KnowledgeSearchService knowledgeSearchService;
    private final EmbeddingService embeddingService;
    private final ConversationMessageProperties messages;

    public LookupFAQAction(
            KnowledgeSearchService knowledgeSearchService,
            EmbeddingService embeddingService,
            ConversationMessageProperties messages
    ) {
        this.knowledgeSearchService = Objects.requireNonNull(
            knowledgeSearchService,
            "KnowledgeSearchService cannot be null"
        );
        this.embeddingService = Objects.requireNonNull(
            embeddingService,
            "EmbeddingService cannot be null"
        );
        this.messages = Objects.requireNonNull(messages, "ConversationMessageProperties cannot be null");
    }

    @Override
    public String getName() {
        return ACTION_NAME;
    }

    @Override
    public ActionResult<String> execute(ActionContext context) {
        logger.info("Executing FAQ lookup for tenant: {}", context.tenantId());

        try {
            // Get the user's query from the conversation
            String userQuery = extractUserQuery(context);
            if (userQuery == null || userQuery.isBlank()) {
                logger.warn("No user query found in conversation context");
                return ActionResult.failure(messages.lookupNoQueryMessage());
            }

            logger.debug("Searching knowledge base with query: {}", userQuery);

            // Try semantic search first (primary method)
            List<KnowledgeSearchService.KnowledgeSearchResult> semanticResults = performSemanticSearch(
                    context.tenantId(),
                    userQuery
            );

            // If semantic search returns results, use them
            if (!semanticResults.isEmpty()) {
                KnowledgeSearchService.KnowledgeSearchResult bestMatch = semanticResults.getFirst();
                KnowledgeEntry entry = bestMatch.entry();
                double similarity = bestMatch.similarityScore();

                logger.info("Found FAQ answer via semantic search for query '{}': {} (similarity: {}, category: {})",
                        userQuery, entry.getQuestion(), String.format("%.2f", similarity), entry.getCategory().value());

                // Create metadata with search results
                Map<String, Object> metadata = new HashMap<>();
                metadata.put("question", entry.getQuestion());
                metadata.put("category", entry.getCategory().value());
                metadata.put("entryId", entry.getId());
                metadata.put("resultsCount", semanticResults.size());
                metadata.put("similarityScore", similarity);
                metadata.put("searchMethod", "semantic");

                return ActionResult.success(entry.getAnswer(), metadata);
            }

            // Fallback to text search if semantic search failed or returned no results
            logger.debug("Semantic search returned no results, falling back to text search");

            List<KnowledgeEntry> textResults = knowledgeSearchService.textSearch(
                    context.tenantId(),
                    userQuery,
                    MAX_RESULTS
            );

            if (textResults.isEmpty()) {
                logger.info("No knowledge entries found for query: {}", userQuery);
                return ActionResult.failure(messages.lookupNoResultsMessage());
            }

            // Get the best match from text search
            KnowledgeEntry bestMatch = textResults.getFirst();
            String answer = bestMatch.getAnswer();

            logger.info("Found FAQ answer via text search for query '{}': {} (category: {})",
                    userQuery, bestMatch.getQuestion(), bestMatch.getCategory().value());

            // Create metadata with search results
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("question", bestMatch.getQuestion());
            metadata.put("category", bestMatch.getCategory().value());
            metadata.put("entryId", bestMatch.getId());
            metadata.put("resultsCount", textResults.size());
            metadata.put("searchMethod", "text");

            return ActionResult.success(answer, metadata);

        } catch (Exception e) {
            logger.error("Failed to lookup FAQ: {}", e.getMessage(), e);
            return ActionResult.failure(messages.lookupErrorMessage());
        }
    }

    @Override
    public boolean canExecute(ActionContext context) {
        // Can execute if we can extract a user query
        return extractUserQuery(context) != null;
    }

    @Override
    public String getDescription() {
        return "Looks up frequently asked questions from the knowledge base";
    }

    /**
     * Extracts the user's query from the conversation context.
     * Takes the last user utterance from the conversation.
     *
     * @param context the action context
     * @return the user's query, or null if not found
     */
    private String extractUserQuery(ActionContext context) {
        // Get the most recent user turn
        List<Turn> turns = context.conversation().getTurns();
        if (turns.isEmpty()) {
            return null;
        }

        // Find the last user turn
        for (int i = turns.size() - 1; i >= 0; i--) {
            Turn turn = turns.get(i);
            if (turn.getRole() == USER) {
                String text = turn.getContent();
                if (text != null && !text.isBlank()) {
                    return text.trim();
                }
            }
        }

        return null;
    }

    /**
     * Performs semantic search using embeddings.
     * <p>
     * This method generates an embedding for the query and performs
     * vector similarity search. If embedding generation fails, returns
     * an empty list (fallback to text search will be triggered).
     *
     * @param tenantId  Tenant ID
     * @param userQuery User's query text
     * @return List of search results with similarity scores, or empty list if failed
     */
    private List<KnowledgeSearchService.KnowledgeSearchResult> performSemanticSearch(
            TenantId tenantId,
            String userQuery
    ) {
        try {
            // Generate embedding for the query
            Result<Embedding> embeddingResult = embeddingService.generateEmbedding(userQuery, EmbeddingType.QUERY);

            if (embeddingResult.isFailure()) {
                logger.warn("Failed to generate embedding for query: {}",
                        embeddingResult.getError().orElse("Unknown error"));
                return List.of();
            }

            Embedding queryEmbedding = embeddingResult.getValue().orElseThrow();

            // Perform semantic search
            List<KnowledgeSearchService.KnowledgeSearchResult> results =
                    knowledgeSearchService.semanticSearch(
                            tenantId,
                            queryEmbedding,
                            MAX_RESULTS,
                            MIN_SIMILARITY_THRESHOLD
                    );

            logger.debug("Semantic search returned {} results", results.size());
            return results;

        } catch (RestClientException e) {
            logger.error("Error during semantic search (HTTP/network failure): {}", e.getMessage(), e);
            return List.of();
        }
    }
}
