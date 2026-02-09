package com.worksphere.secretary.knowledge.domain;

/**
 * Represents the type of text being embedded.
 * Some embedding models (e.g., nomic-embed-text) use different prefixes
 * for queries vs. documents to improve asymmetric search quality.
 */
public enum EmbeddingType {
    /**
     * For documents being indexed into the knowledge base.
     * Models like nomic-embed-text use "search_document: " prefix.
     */
    DOCUMENT,

    /**
     * For search queries against the knowledge base.
     * Models like nomic-embed-text use "search_query: " prefix.
     */
    QUERY
}
