package com.worksphere.secretary.knowledge.infrastructure.openai;

import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestTemplate;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OpenAIEmbeddingServiceTest {

    @Test
    void getEmbeddingDimensions_shouldThrow_forUnknownModel() {
        OpenAIProperties props = mock(OpenAIProperties.class);
        when(props.getEmbeddingModel()).thenReturn("text-embedding-unknown-v99");
        OpenAICircuitBreaker cb = new OpenAICircuitBreaker(5, 60_000);
        RestTemplate rt = mock(RestTemplate.class);

        OpenAIEmbeddingService service = new OpenAIEmbeddingService(rt, props, cb);

        assertThatThrownBy(service::getEmbeddingDimensions)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("text-embedding-unknown-v99");
    }
}
