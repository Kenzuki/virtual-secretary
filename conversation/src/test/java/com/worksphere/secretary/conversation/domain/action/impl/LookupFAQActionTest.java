package com.worksphere.secretary.conversation.domain.action.impl;

import com.worksphere.secretary.conversation.config.ConversationMessageProperties;
import com.worksphere.secretary.conversation.domain.action.ActionContext;
import com.worksphere.secretary.conversation.domain.action.ActionResult;
import com.worksphere.secretary.conversation.domain.model.*;
import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.knowledge.domain.Embedding;
import com.worksphere.secretary.knowledge.domain.EmbeddingService;
import com.worksphere.secretary.knowledge.domain.EmbeddingType;
import com.worksphere.secretary.knowledge.domain.KnowledgeEntry;
import com.worksphere.secretary.knowledge.domain.KnowledgeSearchService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.ResourceAccessException;

import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LookupFAQActionTest {

    @Mock
    private KnowledgeSearchService knowledgeSearchService;

    @Mock
    private EmbeddingService embeddingService;

    @Mock
    private KnowledgeEntry mockEntry;

    private LookupFAQAction action;
    private TenantId tenantId;
    private Conversation conversation;

    @BeforeEach
    void setUp() {
        action = new LookupFAQAction(knowledgeSearchService, embeddingService, ConversationMessageProperties.withDefaults());
        tenantId = new TenantId(UUID.randomUUID());
        conversation = Conversation.start(tenantId.value(), CallerId.of("+1234567890"));
    }

    @Test
    void shouldHaveCorrectName() {
        // Then
        assertThat(action.getName()).isEqualTo("LOOKUP_FAQ");
    }

    @Test
    void shouldHaveDescription() {
        // When
        String description = action.getDescription();

        // Then
        assertThat(description).isNotBlank();
        assertThat(description).containsIgnoringCase("knowledge");
    }

    @Test
    void shouldFindAnswerUsingSemanticSearch() {
        // Given
        conversation = addUserTurn(conversation, "When are you open?");
        ConversationSlot slots = ConversationSlot.empty();
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.INFO_QUERY), slots);

        float[] embeddingVector = new float[1536];
        Arrays.fill(embeddingVector, 0.1f);
        Embedding queryEmbedding = Embedding.of(embeddingVector);

        UUID entryId = UUID.randomUUID();
        when(mockEntry.getId()).thenReturn(entryId);
        when(mockEntry.getQuestion()).thenReturn("What are your hours?");
        when(mockEntry.getAnswer()).thenReturn("We're open 9 AM - 5 PM Monday to Friday");
        when(mockEntry.getCategory()).thenReturn(com.worksphere.secretary.knowledge.domain.KnowledgeCategory.of("hours"));

        KnowledgeSearchService.KnowledgeSearchResult searchResult =
            new KnowledgeSearchService.KnowledgeSearchResult(mockEntry, 0.85);

        when(embeddingService.generateEmbedding("When are you open?", EmbeddingType.QUERY))
            .thenReturn(Result.success(queryEmbedding));
        when(knowledgeSearchService.semanticSearch(eq(tenantId), eq(queryEmbedding), anyInt(), anyDouble()))
            .thenReturn(List.of(searchResult));

        // When
        ActionResult<String> result = action.execute(context);

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getData()).isPresent();
        assertThat(result.getData().get()).isEqualTo("We're open 9 AM - 5 PM Monday to Friday");
        assertThat(result.getMetadata("searchMethod")).isEqualTo("semantic");
        assertThat(result.getMetadata("similarityScore")).isEqualTo(0.85);
        assertThat(result.getMetadata("question")).isEqualTo("What are your hours?");
        assertThat(result.getMetadata("category")).isEqualTo("hours");
        assertThat(result.getMetadata("entryId")).isEqualTo(entryId);
        assertThat(result.getMetadata("resultsCount")).isEqualTo(1);

        verify(embeddingService).generateEmbedding("When are you open?", EmbeddingType.QUERY);
        verify(knowledgeSearchService).semanticSearch(eq(tenantId), eq(queryEmbedding), anyInt(), anyDouble());
        verifyNoMoreInteractions(knowledgeSearchService); // Should not fallback to text search
    }

    @Test
    void shouldFallbackToTextSearchWhenEmbeddingFails() {
        // Given
        conversation = addUserTurn(conversation, "What's your phone number?");
        ConversationSlot slots = ConversationSlot.empty();
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.INFO_QUERY), slots);

        UUID entryId = UUID.randomUUID();
        when(mockEntry.getId()).thenReturn(entryId);
        when(mockEntry.getQuestion()).thenReturn("How can I contact you?");
        when(mockEntry.getAnswer()).thenReturn("Call us at 555-1234");
        when(mockEntry.getCategory()).thenReturn(com.worksphere.secretary.knowledge.domain.KnowledgeCategory.of("contact"));

        when(embeddingService.generateEmbedding("What's your phone number?", EmbeddingType.QUERY))
            .thenReturn(Result.failure("OpenAI API unavailable"));
        when(knowledgeSearchService.textSearch(eq(tenantId), eq("What's your phone number?"), anyInt()))
            .thenReturn(List.of(mockEntry));

        // When
        ActionResult<String> result = action.execute(context);

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getData()).isPresent();
        assertThat(result.getData().get()).isEqualTo("Call us at 555-1234");
        assertThat(result.getMetadata("searchMethod")).isEqualTo("text");
        assertThat(result.hasMetadata("similarityScore")).isFalse(); // Text search doesn't have similarity
        assertThat(result.getMetadata("question")).isEqualTo("How can I contact you?");

        verify(embeddingService).generateEmbedding("What's your phone number?", EmbeddingType.QUERY);
        verify(knowledgeSearchService).textSearch(eq(tenantId), eq("What's your phone number?"), anyInt());
    }

    @Test
    void shouldFallbackToTextSearchWhenSemanticSearchReturnsNoResults() {
        // Given
        conversation = addUserTurn(conversation, "Do you accept walk-ins?");
        ConversationSlot slots = ConversationSlot.empty();
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.INFO_QUERY), slots);

        float[] embeddingVector = new float[1536];
        Arrays.fill(embeddingVector, 0.1f);
        Embedding queryEmbedding = Embedding.of(embeddingVector);

        UUID entryId = UUID.randomUUID();
        when(mockEntry.getId()).thenReturn(entryId);
        when(mockEntry.getQuestion()).thenReturn("Walk-in appointments");
        when(mockEntry.getAnswer()).thenReturn("Yes, walk-ins are welcome");
        when(mockEntry.getCategory()).thenReturn(com.worksphere.secretary.knowledge.domain.KnowledgeCategory.of("policy"));

        when(embeddingService.generateEmbedding("Do you accept walk-ins?", EmbeddingType.QUERY))
            .thenReturn(Result.success(queryEmbedding));
        when(knowledgeSearchService.semanticSearch(eq(tenantId), eq(queryEmbedding), anyInt(), anyDouble()))
            .thenReturn(List.of()); // Empty list - no semantic results
        when(knowledgeSearchService.textSearch(eq(tenantId), eq("Do you accept walk-ins?"), anyInt()))
            .thenReturn(List.of(mockEntry));

        // When
        ActionResult<String> result = action.execute(context);

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getData()).isPresent();
        assertThat(result.getData().get()).isEqualTo("Yes, walk-ins are welcome");
        assertThat(result.getMetadata("searchMethod")).isEqualTo("text");

        verify(embeddingService).generateEmbedding("Do you accept walk-ins?", EmbeddingType.QUERY);
        verify(knowledgeSearchService).semanticSearch(eq(tenantId), eq(queryEmbedding), anyInt(), anyDouble());
        verify(knowledgeSearchService).textSearch(eq(tenantId), eq("Do you accept walk-ins?"), anyInt());
    }

    @Test
    void shouldFailWhenNoResultsFoundInBothSearches() {
        // Given
        conversation = addUserTurn(conversation, "Do you sell cars?");
        ConversationSlot slots = ConversationSlot.empty();
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.INFO_QUERY), slots);

        float[] embeddingVector = new float[1536];
        Arrays.fill(embeddingVector, 0.1f);
        Embedding queryEmbedding = Embedding.of(embeddingVector);

        when(embeddingService.generateEmbedding("Do you sell cars?", EmbeddingType.QUERY))
            .thenReturn(Result.success(queryEmbedding));
        when(knowledgeSearchService.semanticSearch(eq(tenantId), eq(queryEmbedding), anyInt(), anyDouble()))
            .thenReturn(List.of()); // No semantic results
        when(knowledgeSearchService.textSearch(eq(tenantId), eq("Do you sell cars?"), anyInt()))
            .thenReturn(List.of()); // No text results

        // When
        ActionResult<String> result = action.execute(context);

        // Then
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorMessage().orElse("")).contains("Nie udało mi się znaleźć odpowiedzi");
        assertThat(result.getErrorMessage().orElse("")).contains("porozmawiać z kimś");

        verify(embeddingService).generateEmbedding("Do you sell cars?", EmbeddingType.QUERY);
        verify(knowledgeSearchService).semanticSearch(eq(tenantId), eq(queryEmbedding), anyInt(), anyDouble());
        verify(knowledgeSearchService).textSearch(eq(tenantId), eq("Do you sell cars?"), anyInt());
    }

    @Test
    void shouldFailWhenNoUserQueryFound() {
        // Given - conversation with no user turns
        ConversationSlot slots = ConversationSlot.empty();
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.INFO_QUERY), slots);

        // When
        ActionResult<String> result = action.execute(context);

        // Then
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorMessage().orElse("")).contains("Nie udało mi się ustalić informacji");
        verifyNoInteractions(embeddingService);
        verifyNoInteractions(knowledgeSearchService);
    }

    @Test
    void shouldExtractQueryFromLastUserTurn() {
        // Given - conversation with multiple turns
        conversation = addUserTurn(conversation, "Hi there");
        conversation = addAssistantTurn(conversation, "Hello! How can I help?");
        conversation = addUserTurn(conversation, "What are your hours?");
        ConversationSlot slots = ConversationSlot.empty();
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.INFO_QUERY), slots);

        float[] embeddingVector = new float[1536];
        Arrays.fill(embeddingVector, 0.1f);
        Embedding queryEmbedding = Embedding.of(embeddingVector);

        UUID entryId = UUID.randomUUID();
        when(mockEntry.getId()).thenReturn(entryId);
        when(mockEntry.getQuestion()).thenReturn("Business hours");
        when(mockEntry.getAnswer()).thenReturn("9-5 weekdays");
        when(mockEntry.getCategory()).thenReturn(com.worksphere.secretary.knowledge.domain.KnowledgeCategory.of("hours"));

        KnowledgeSearchService.KnowledgeSearchResult searchResult =
            new KnowledgeSearchService.KnowledgeSearchResult(mockEntry, 0.75);

        when(embeddingService.generateEmbedding("What are your hours?", EmbeddingType.QUERY))
            .thenReturn(Result.success(queryEmbedding));
        when(knowledgeSearchService.semanticSearch(eq(tenantId), eq(queryEmbedding), anyInt(), anyDouble()))
            .thenReturn(List.of(searchResult));

        // When
        ActionResult<String> result = action.execute(context);

        // Then
        assertThat(result.isSuccess()).isTrue();
        verify(embeddingService).generateEmbedding("What are your hours?", EmbeddingType.QUERY); // Last user turn, not "Hi there"
    }

    @Test
    void shouldHandleSemanticSearchException() {
        // Given
        conversation = addUserTurn(conversation, "When are you open?");
        ConversationSlot slots = ConversationSlot.empty();
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.INFO_QUERY), slots);

        float[] embeddingVector = new float[1536];
        Arrays.fill(embeddingVector, 0.1f);
        Embedding queryEmbedding = Embedding.of(embeddingVector);

        UUID entryId = UUID.randomUUID();
        when(mockEntry.getId()).thenReturn(entryId);
        when(mockEntry.getQuestion()).thenReturn("What are your hours?");
        when(mockEntry.getAnswer()).thenReturn("We're open 9 AM - 5 PM");
        when(mockEntry.getCategory()).thenReturn(com.worksphere.secretary.knowledge.domain.KnowledgeCategory.of("hours"));

        when(embeddingService.generateEmbedding("When are you open?", EmbeddingType.QUERY))
            .thenReturn(Result.success(queryEmbedding));
        when(knowledgeSearchService.semanticSearch(eq(tenantId), eq(queryEmbedding), anyInt(), anyDouble()))
            .thenThrow(new ResourceAccessException("Network timeout during semantic search"));
        when(knowledgeSearchService.textSearch(eq(tenantId), eq("When are you open?"), anyInt()))
            .thenReturn(List.of(mockEntry));

        // When
        ActionResult<String> result = action.execute(context);

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getData()).isPresent();
        assertThat(result.getMetadata("searchMethod")).isEqualTo("text");
        verify(knowledgeSearchService).textSearch(eq(tenantId), eq("When are you open?"), anyInt());
    }

    @Test
    void shouldHandleGeneralException() {
        // Given
        conversation = addUserTurn(conversation, "When are you open?");
        ConversationSlot slots = ConversationSlot.empty();
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.INFO_QUERY), slots);

        when(embeddingService.generateEmbedding("When are you open?", EmbeddingType.QUERY))
            .thenThrow(new RuntimeException("Service unavailable"));

        // When
        ActionResult<String> result = action.execute(context);

        // Then — RuntimeException propagates to execute()'s outer catch, not swallowed by performSemanticSearch
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorMessage().orElse("")).contains("Aktualnie mam problem");
    }

    @Test
    void canExecute_shouldReturnTrueWhenUserQueryPresent() {
        // Given
        conversation = addUserTurn(conversation, "What are your hours?");
        ConversationSlot slots = ConversationSlot.empty();
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.INFO_QUERY), slots);

        // When & Then
        assertThat(action.canExecute(context)).isTrue();
    }

    @Test
    void canExecute_shouldReturnFalseWhenNoUserQuery() {
        // Given - empty conversation
        ConversationSlot slots = ConversationSlot.empty();
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.INFO_QUERY), slots);

        // When & Then
        assertThat(action.canExecute(context)).isFalse();
    }

    @Test
    void shouldReturnMultipleResultsMetadata() {
        // Given
        conversation = addUserTurn(conversation, "booking policy");
        ConversationSlot slots = ConversationSlot.empty();
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.INFO_QUERY), slots);

        float[] embeddingVector = new float[1536];
        Arrays.fill(embeddingVector, 0.1f);
        Embedding queryEmbedding = Embedding.of(embeddingVector);

        UUID entryId1 = UUID.randomUUID();
        UUID entryId2 = UUID.randomUUID();

        KnowledgeEntry entry1 = mock(KnowledgeEntry.class);
        when(entry1.getId()).thenReturn(entryId1);
        when(entry1.getQuestion()).thenReturn("Cancellation policy");
        when(entry1.getAnswer()).thenReturn("Cancel 24h in advance");
        when(entry1.getCategory()).thenReturn(com.worksphere.secretary.knowledge.domain.KnowledgeCategory.of("policy"));

        KnowledgeEntry entry2 = mock(KnowledgeEntry.class);
        // entry2 is used only in the results list, not accessed directly

        KnowledgeSearchService.KnowledgeSearchResult result1 =
            new KnowledgeSearchService.KnowledgeSearchResult(entry1, 0.90);
        KnowledgeSearchService.KnowledgeSearchResult result2 =
            new KnowledgeSearchService.KnowledgeSearchResult(entry2, 0.75);

        when(embeddingService.generateEmbedding("booking policy", EmbeddingType.QUERY))
            .thenReturn(Result.success(queryEmbedding));
        when(knowledgeSearchService.semanticSearch(eq(tenantId), eq(queryEmbedding), anyInt(), anyDouble()))
            .thenReturn(List.of(result1, result2));

        // When
        ActionResult<String> result = action.execute(context);

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getData()).contains("Cancel 24h in advance"); // Best match
        assertThat(result.getMetadata("resultsCount")).isEqualTo(2);
        assertThat(result.getMetadata("similarityScore")).isEqualTo(0.90); // Best match score
    }

    @Test
    void shouldRespectMinimumSimilarityThreshold() {
        // Given
        conversation = addUserTurn(conversation, "random query");
        ConversationSlot slots = ConversationSlot.empty();
        ActionContext context = new ActionContext(tenantId, conversation, Intent.of(IntentType.INFO_QUERY), slots);

        float[] embeddingVector = new float[1536];
        Arrays.fill(embeddingVector, 0.1f);
        Embedding queryEmbedding = Embedding.of(embeddingVector);

        when(embeddingService.generateEmbedding("random query", EmbeddingType.QUERY))
            .thenReturn(Result.success(queryEmbedding));
        when(knowledgeSearchService.semanticSearch(eq(tenantId), eq(queryEmbedding), anyInt(), eq(0.6)))
            .thenReturn(List.of());

        UUID entryId = UUID.randomUUID();
        when(mockEntry.getId()).thenReturn(entryId);
        when(mockEntry.getQuestion()).thenReturn("FAQ");
        when(mockEntry.getAnswer()).thenReturn("Answer");
        when(mockEntry.getCategory()).thenReturn(com.worksphere.secretary.knowledge.domain.KnowledgeCategory.of("general"));

        when(knowledgeSearchService.textSearch(eq(tenantId), eq("random query"), anyInt()))
            .thenReturn(List.of(mockEntry));

        // When
        ActionResult<String> result = action.execute(context);

        // Then
        assertThat(result.isSuccess()).isTrue();
        verify(knowledgeSearchService).semanticSearch(eq(tenantId), eq(queryEmbedding), anyInt(), eq(0.6));
    }

    // Helper methods

    private Conversation addUserTurn(Conversation conv, String content) {
        conv.addUserTurn(content, null, Collections.emptyMap(), null);
        return conv;
    }

    private Conversation addAssistantTurn(Conversation conv, String content) {
        conv.addAssistantTurn(content);
        return conv;
    }
}
