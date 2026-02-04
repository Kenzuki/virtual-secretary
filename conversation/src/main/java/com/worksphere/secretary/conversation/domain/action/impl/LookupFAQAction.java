package com.worksphere.secretary.conversation.domain.action.impl;

import com.worksphere.secretary.conversation.domain.action.Action;
import com.worksphere.secretary.conversation.domain.action.ActionContext;
import com.worksphere.secretary.conversation.domain.action.ActionResult;
import com.worksphere.secretary.conversation.domain.model.Turn;
import com.worksphere.secretary.knowledge.domain.KnowledgeEntry;
import com.worksphere.secretary.knowledge.domain.KnowledgeSearchService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Action for looking up frequently asked questions from the knowledge base.
 * <p>
 * This action searches the knowledge base for relevant information
 * to answer the user's question. It uses text search to find matching
 * FAQ entries.
 * <p>
 * The action returns the most relevant answer found, or a failure
 * if no relevant information is available.
 */
public class LookupFAQAction implements Action<String> {

    private static final Logger logger = LoggerFactory.getLogger(LookupFAQAction.class);
    private static final String ACTION_NAME = "LOOKUP_FAQ";

    private static final int MAX_RESULTS = 5;
    private static final double MIN_CONFIDENCE_THRESHOLD = 0.3;

    private final KnowledgeSearchService knowledgeSearchService;

    public LookupFAQAction(KnowledgeSearchService knowledgeSearchService) {
        this.knowledgeSearchService = Objects.requireNonNull(
            knowledgeSearchService,
            "KnowledgeSearchService cannot be null"
        );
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
                return ActionResult.failure("Unable to determine what information you're looking for");
            }

            logger.debug("Searching knowledge base with query: {}", userQuery);

            // Search the knowledge base
            List<KnowledgeEntry> results = knowledgeSearchService.textSearch(
                context.tenantId(),
                userQuery,
                MAX_RESULTS
            );

            if (results.isEmpty()) {
                logger.info("No knowledge entries found for query: {}", userQuery);
                return ActionResult.failure(
                    "I couldn't find information about that. Would you like to speak with someone from our team?"
                );
            }

            // Get the best match (first result from text search)
            KnowledgeEntry bestMatch = results.getFirst();
            String answer = bestMatch.getAnswer();

            logger.info("Found FAQ answer for query '{}': {} (category: {})",
                userQuery, bestMatch.getQuestion(), bestMatch.getCategory().value());

            // Create metadata with search results
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("question", bestMatch.getQuestion());
            metadata.put("category", bestMatch.getCategory().value());
            metadata.put("entryId", bestMatch.getId());
            metadata.put("resultsCount", results.size());

            return ActionResult.success(answer, metadata);

        } catch (Exception e) {
            logger.error("Failed to lookup FAQ: {}", e.getMessage(), e);
            return ActionResult.failure("I'm having trouble accessing our knowledge base right now");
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
            if (turn.getRole() == com.worksphere.secretary.conversation.domain.model.TurnRole.USER) {
                String text = turn.getContent();
                if (text != null && !text.isBlank()) {
                    return text.trim();
                }
            }
        }

        return null;
    }
}
