package com.worksphere.secretary.knowledge.infrastructure.embedding.local;

import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.knowledge.domain.Embedding;
import com.worksphere.secretary.knowledge.domain.EmbeddingType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.RestClientException;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LocalEmbeddingServiceTest {

    @Mock
    private OllamaEmbeddingClient mockClient;

    @Mock
    private LocalEmbeddingProperties mockProperties;

    private LocalEmbeddingService service;

    @BeforeEach
    void setUp() {
        when(mockProperties.getModelName()).thenReturn("mxbai-embed-large");
        when(mockProperties.getDimensions()).thenReturn(1024);
        lenient().when(mockProperties.getMaxTokens()).thenReturn(512);

        // Mock prefix configuration (disabled by default for backward compatibility)
        LocalEmbeddingProperties.PrefixConfiguration prefixConfig =
                new LocalEmbeddingProperties.PrefixConfiguration();
        prefixConfig.setEnabled(false);
        lenient().when(mockProperties.getPrefixes()).thenReturn(prefixConfig);

        service = new LocalEmbeddingService(mockClient, mockProperties);
    }

    @Test
    void shouldGenerateEmbedding_WhenTextValid() {
        // Given
        String text = "What is the refund policy?";
        float[] mockVector = new float[1024];
        Arrays.fill(mockVector, 0.5f);

        when(mockClient.generateEmbedding(text)).thenReturn(mockVector);

        // When
        Result<Embedding> result = service.generateEmbedding(text, EmbeddingType.DOCUMENT);

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isPresent();

        Embedding embedding = result.getValue().get();
        assertThat(embedding.getDimensions()).isEqualTo(1024);

        verify(mockClient).generateEmbedding(text);
    }

    @Test
    void shouldReturnFailure_WhenTextIsBlank() {
        // When
        Result<Embedding> result = service.generateEmbedding("", EmbeddingType.DOCUMENT);

        // Then
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getError()).isPresent();
        assertThat(result.getError().get()).contains("blank text");
    }

    @Test
    void shouldReturnFailure_WhenClientThrowsException() {
        // Given
        String text = "What is the refund policy?";
        when(mockClient.generateEmbedding(anyString()))
                .thenThrow(new RestClientException("Ollama service unavailable"));

        // When
        Result<Embedding> result = service.generateEmbedding(text, EmbeddingType.DOCUMENT);

        // Then
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getError()).isPresent();
        assertThat(result.getError().get()).contains("Failed to generate local embedding");
    }

    @Test
    void shouldReturnFailure_WhenDimensionMismatch() {
        // Given
        String text = "What is the refund policy?";
        float[] wrongSizeVector = new float[768]; // Expected 1024

        when(mockClient.generateEmbedding(text)).thenReturn(wrongSizeVector);

        // When
        Result<Embedding> result = service.generateEmbedding(text, EmbeddingType.DOCUMENT);

        // Then
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getError()).isPresent();
        assertThat(result.getError().get()).contains("dimension mismatch");
    }

    @Test
    void shouldGenerateEmbeddings_WhenBatchValid() {
        // Given
        String[] texts = {
                "What is the refund policy?",
                "How to cancel an order?"
        };

        float[] vector1 = new float[1024];
        float[] vector2 = new float[1024];
        Arrays.fill(vector1, 0.5f);
        Arrays.fill(vector2, 0.7f);

        when(mockClient.generateEmbeddings(texts))
                .thenReturn(Arrays.asList(vector1, vector2));

        // When
        Result<Embedding[]> result = service.generateEmbeddings(texts, EmbeddingType.DOCUMENT);

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isPresent();

        Embedding[] embeddings = result.getValue().get();
        assertThat(embeddings).hasSize(2);
        assertThat(embeddings[0].getDimensions()).isEqualTo(1024);
        assertThat(embeddings[1].getDimensions()).isEqualTo(1024);

        verify(mockClient).generateEmbeddings(texts);
    }

    @Test
    void shouldReturnFailure_WhenBatchContainsBlankText() {
        // Given
        String[] texts = {"What is the refund policy?", "", "How to cancel?"};

        // When
        Result<Embedding[]> result = service.generateEmbeddings(texts, EmbeddingType.DOCUMENT);

        // Then
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getError()).isPresent();
        assertThat(result.getError().get()).contains("blank texts");
    }

    @Test
    void shouldReturnFailure_WhenBatchClientThrowsException() {
        // Given
        String[] texts = {"What is the refund policy?"};
        when(mockClient.generateEmbeddings(texts))
                .thenThrow(new RestClientException("Network error"));

        // When
        Result<Embedding[]> result = service.generateEmbeddings(texts, EmbeddingType.DOCUMENT);

        // Then
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getError()).isPresent();
        assertThat(result.getError().get()).contains("Failed to generate local embeddings");
    }

    @Test
    void shouldReturnModelName() {
        // When
        String modelName = service.getModelName();

        // Then
        assertThat(modelName).isEqualTo("mxbai-embed-large");
    }

    @Test
    void shouldReturnEmbeddingDimensions() {
        // When
        int dimensions = service.getEmbeddingDimensions();

        // Then
        assertThat(dimensions).isEqualTo(1024);
    }

    @Nested
    class TruncationTests {

        private static final int DIMS = 1024;
        private final float[] mockVector = new float[DIMS];

        /** Builds a service with prefixes enabled and the given query/doc prefix and token limit. */
        private LocalEmbeddingService buildService(String prefix, int maxTokens) {
            LocalEmbeddingProperties props = new LocalEmbeddingProperties();
            props.setModelName("test-model");
            props.setDimensions(DIMS);
            props.setMaxTokens(maxTokens);

            LocalEmbeddingProperties.PrefixConfiguration prefixConfig =
                    new LocalEmbeddingProperties.PrefixConfiguration();
            prefixConfig.setEnabled(true);
            prefixConfig.setQuery(prefix);
            prefixConfig.setDocument(prefix);
            props.setPrefixes(prefixConfig);

            lenient().when(mockClient.generateEmbedding(anyString())).thenReturn(mockVector);
            return new LocalEmbeddingService(mockClient, props);
        }

        @Test
        void shouldNotTruncate_WhenAsciiTextFitsInTokenBudget() {
            // prefix "q:" = ceil(2/4) = 1 token; available = 512 - 1 = 511 tokens
            // text "What is the refund policy?" = ceil(26/4) = 7 tokens → fits
            LocalEmbeddingService svc = buildService("q:", 512);
            String text = "What is the refund policy?";

            Result<Embedding> result = svc.generateEmbedding(text, EmbeddingType.QUERY);

            assertThat(result.isSuccess()).isTrue();
            ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
            verify(mockClient).generateEmbedding(captor.capture());
            assertThat(captor.getValue()).isEqualTo("q:" + text);
        }

        @Test
        void shouldTruncate_WhenCJKTextExceedsTokenBudget() {
            // prefix "q:" = 1 token; maxTokens=5; available=4
            // each CJK char = 2 tokens; budget=4 → max 2 CJK chars
            LocalEmbeddingService svc = buildService("q:", 5);
            String text = "你好世界加油"; // 6 CJK chars = 12 tokens > 4

            assertThat(svc.estimateTokens(text)).isEqualTo(12);
            assertThat(svc.estimateTokens("你好")).isEqualTo(4);

            Result<Embedding> result = svc.generateEmbedding(text, EmbeddingType.QUERY);

            assertThat(result.isSuccess()).isTrue();
            ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
            verify(mockClient).generateEmbedding(captor.capture());
            assertThat(captor.getValue()).isEqualTo("q:你好");
        }

        @Test
        void shouldTruncate_WhenEmojiTextExceedsTokenBudget() {
            // prefix "q" = 1 token; maxTokens=4; available=3
            // each emoji (U+1F600, cp > 0xFFFF) = 3 tokens; budget=3 → max 1 emoji
            LocalEmbeddingService svc = buildService("q", 4);
            String twoEmojis = "\uD83D\uDE00\uD83D\uDE00"; // 😀😀

            assertThat(svc.estimateTokens("\uD83D\uDE00")).isEqualTo(3);
            assertThat(svc.estimateTokens(twoEmojis)).isEqualTo(6);

            Result<Embedding> result = svc.generateEmbedding(twoEmojis, EmbeddingType.QUERY);

            assertThat(result.isSuccess()).isTrue();
            ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
            verify(mockClient).generateEmbedding(captor.capture());
            assertThat(captor.getValue()).isEqualTo("q\uD83D\uDE00");
        }

        @Test
        void shouldTruncate_WhenAsciiTextExceedsTokenBudget() {
            // prefix "q:" = 1 token; maxTokens=3; available=2 tokens
            // ASCII: ceil(n/4) ≤ 2 → max 8 chars
            LocalEmbeddingService svc = buildService("q:", 3);
            String text = "Hello, World!"; // 13 chars = ceil(13/4)=4 tokens > 2

            assertThat(svc.estimateTokens(text)).isEqualTo(4);
            assertThat(svc.estimateTokens("Hello, W")).isEqualTo(2); // 8 chars = 2 tokens

            Result<Embedding> result = svc.generateEmbedding(text, EmbeddingType.QUERY);

            assertThat(result.isSuccess()).isTrue();
            ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
            verify(mockClient).generateEmbedding(captor.capture());
            assertThat(captor.getValue()).isEqualTo("q:Hello, W");
        }

        @Test
        void shouldReturnEmpty_WhenPrefixAloneExceedsTokenBudget() {
            // prefix "search_document: " = 17 chars = ceil(17/4) = 5 tokens
            // maxTokens=3 → available = -2 → guard triggers → text part = ""
            LocalEmbeddingService svc = buildService("search_document: ", 3);
            String text = "Hello";

            Result<Embedding> result = svc.generateEmbedding(text, EmbeddingType.QUERY);

            assertThat(result.isSuccess()).isTrue();
            ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
            verify(mockClient).generateEmbedding(captor.capture());
            // text part is empty; client receives only the prefix
            assertThat(captor.getValue()).isEqualTo("search_document: ");
        }
    }
}
