package com.worksphere.secretary.knowledge.infrastructure.embedding;

import com.worksphere.secretary.knowledge.domain.EmbeddingService;
import com.worksphere.secretary.knowledge.infrastructure.embedding.local.LocalEmbeddingConfiguration;
import com.worksphere.secretary.knowledge.infrastructure.embedding.local.LocalEmbeddingProperties;
import com.worksphere.secretary.knowledge.infrastructure.embedding.local.LocalEmbeddingService;
import com.worksphere.secretary.knowledge.infrastructure.embedding.local.OllamaEmbeddingClient;
import com.worksphere.secretary.knowledge.infrastructure.openai.OpenAIConfiguration;
import com.worksphere.secretary.knowledge.infrastructure.openai.OpenAIEmbeddingService;
import com.worksphere.secretary.knowledge.infrastructure.openai.OpenAIProperties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for embedding provider selection via configuration.
 */
class EmbeddingProviderSwitchingTest {

    @SpringBootTest(classes = {
            EmbeddingServiceConfiguration.class,
            LocalEmbeddingConfiguration.class,
            LocalEmbeddingProperties.class,
            OllamaEmbeddingClient.class,
            LocalEmbeddingService.class,
            OpenAIConfiguration.class,
            OpenAIProperties.class,
            OpenAIEmbeddingService.class
    })
    @TestPropertySource(properties = {
            "embedding.provider=LOCAL",
            "embedding.local.api-url=http://localhost:11434",
            "embedding.local.model-name=mxbai-embed-large",
            "embedding.local.dimensions=1024"
    })
    static class LocalProviderTest {

        @Autowired
        private ApplicationContext context;

        @Test
        void shouldInjectLocalEmbeddingService_WhenProviderIsLocal() {
            // When
            EmbeddingService service = context.getBean(EmbeddingService.class);

            // Then
            assertThat(service).isInstanceOf(LocalEmbeddingService.class);
            assertThat(service.getModelName()).isEqualTo("mxbai-embed-large");
            assertThat(service.getEmbeddingDimensions()).isEqualTo(1024);
        }

        @Test
        void shouldNotInjectOpenAIService_WhenProviderIsLocal() {
            // When/Then
            assertThat(context.getBeansOfType(OpenAIEmbeddingService.class)).isEmpty();
        }
    }

    @SpringBootTest(classes = {
            EmbeddingServiceConfiguration.class,
            LocalEmbeddingConfiguration.class,
            LocalEmbeddingProperties.class,
            OllamaEmbeddingClient.class,
            LocalEmbeddingService.class,
            OpenAIConfiguration.class,
            OpenAIProperties.class,
            OpenAIEmbeddingService.class
    })
    @TestPropertySource(properties = {
            "embedding.provider=OPENAI",
            "openai.api-key=test-key",
            "openai.embedding-model=text-embedding-3-small"
    })
    static class OpenAIProviderTest {

        @Autowired
        private ApplicationContext context;

        @Test
        void shouldInjectOpenAIEmbeddingService_WhenProviderIsOpenAI() {
            // When
            EmbeddingService service = context.getBean(EmbeddingService.class);

            // Then
            assertThat(service).isInstanceOf(OpenAIEmbeddingService.class);
            assertThat(service.getModelName()).isEqualTo("text-embedding-3-small");
            assertThat(service.getEmbeddingDimensions()).isEqualTo(1536);
        }

        @Test
        void shouldNotInjectLocalService_WhenProviderIsOpenAI() {
            // When/Then
            assertThat(context.getBeansOfType(LocalEmbeddingService.class)).isEmpty();
        }
    }

    @SpringBootTest(classes = {
            EmbeddingServiceConfiguration.class,
            LocalEmbeddingConfiguration.class,
            LocalEmbeddingProperties.class,
            OllamaEmbeddingClient.class,
            LocalEmbeddingService.class,
            OpenAIConfiguration.class,
            OpenAIProperties.class,
            OpenAIEmbeddingService.class
    })
    @TestPropertySource(properties = {
            // No embedding.provider specified - should default to OPENAI
            "openai.api-key=test-key",
            "openai.embedding-model=text-embedding-3-small"
    })
    static class DefaultProviderTest {

        @Autowired
        private ApplicationContext context;

        @Test
        void shouldDefaultToOpenAI_WhenProviderNotSpecified() {
            // When
            EmbeddingService service = context.getBean(EmbeddingService.class);

            // Then - Should default to OpenAI due to matchIfMissing=true
            assertThat(service).isInstanceOf(OpenAIEmbeddingService.class);
        }
    }

    @SpringBootTest(classes = {
            EmbeddingServiceConfiguration.class,
            LocalEmbeddingConfiguration.class,
            LocalEmbeddingProperties.class,
            OllamaEmbeddingClient.class,
            LocalEmbeddingService.class,
            OpenAIConfiguration.class,
            OpenAIProperties.class,
            OpenAIEmbeddingService.class
    })
    @TestPropertySource(properties = {
            "embedding.provider=OPENAI",
            "openai.api-key=test-key",
            "openai.embedding-model=text-embedding-3-large"
    })
    static class LargeModelTest {

        @Autowired
        private ApplicationContext context;

        @Test
        void shouldReturn3072Dimensions_ForLargeModel() {
            EmbeddingService service = context.getBean(EmbeddingService.class);
            assertThat(service.getEmbeddingDimensions()).isEqualTo(3072);
        }
    }
}
