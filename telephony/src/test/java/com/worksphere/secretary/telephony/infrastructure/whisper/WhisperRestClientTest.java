package com.worksphere.secretary.telephony.infrastructure.whisper;

import com.worksphere.secretary.telephony.config.WhisperSTTProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("WhisperRestClient - Speaches API integration")
class WhisperRestClientTest {

    @Mock
    private RestTemplate restTemplate;

    private WhisperRestClient client;

    private static final String BASE_URL = "http://localhost:8090";
    private static final String MODEL = "Systran/faster-whisper-tiny";
    private static final String LANGUAGE = "pl";

    @BeforeEach
    void setUp() {
        WhisperSTTProperties properties = new WhisperSTTProperties(
                BASE_URL, MODEL, LANGUAGE, Duration.ofSeconds(30),
                new WhisperSTTProperties.SilenceDetectionConfig(700, 300, 15000, 200)
        );
        client = new WhisperRestClient(restTemplate, properties);
    }

    @Test
    @DisplayName("Should return transcribed text on successful response")
    void shouldReturnTranscribedText() {
        // Given
        byte[] wavBytes = new byte[]{1, 2, 3, 4};
        WhisperTranscriptionResponse response = new WhisperTranscriptionResponse("Cześć, jak się masz?");
        when(restTemplate.postForObject(
                eq(BASE_URL + "/v1/audio/transcriptions"),
                any(HttpEntity.class),
                eq(WhisperTranscriptionResponse.class)
        )).thenReturn(response);

        // When
        String result = client.transcribe(wavBytes);

        // Then
        assertThat(result).isEqualTo("Cześć, jak się masz?");
    }

    @Test
    @DisplayName("Should send correct multipart form data")
    @SuppressWarnings("unchecked")
    void shouldSendCorrectMultipartData() {
        // Given
        byte[] wavBytes = new byte[]{1, 2, 3};
        when(restTemplate.postForObject(
                any(String.class), any(HttpEntity.class), eq(WhisperTranscriptionResponse.class)
        )).thenReturn(new WhisperTranscriptionResponse("test"));

        ArgumentCaptor<HttpEntity<MultiValueMap<String, Object>>> captor = ArgumentCaptor.forClass(HttpEntity.class);

        // When
        client.transcribe(wavBytes);

        // Then
        org.mockito.Mockito.verify(restTemplate).postForObject(
                eq(BASE_URL + "/v1/audio/transcriptions"),
                captor.capture(),
                eq(WhisperTranscriptionResponse.class)
        );

        MultiValueMap<String, Object> body = captor.getValue().getBody();
        assertThat(body).isNotNull();
        assertThat(body.getFirst("model")).isEqualTo(MODEL);
        assertThat(body.getFirst("language")).isEqualTo(LANGUAGE);
        assertThat(body.getFirst("file")).isNotNull();
    }

    @Test
    @DisplayName("Should return empty string for null response")
    void shouldReturnEmptyForNullResponse() {
        // Given
        when(restTemplate.postForObject(any(String.class), any(HttpEntity.class), eq(WhisperTranscriptionResponse.class)))
                .thenReturn(null);

        // When
        String result = client.transcribe(new byte[]{1, 2, 3});

        // Then
        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("Should return empty string for blank text response")
    void shouldReturnEmptyForBlankResponse() {
        // Given
        when(restTemplate.postForObject(any(String.class), any(HttpEntity.class), eq(WhisperTranscriptionResponse.class)))
                .thenReturn(new WhisperTranscriptionResponse("  "));

        // When
        String result = client.transcribe(new byte[]{1, 2, 3});

        // Then
        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("Should return empty string for null/empty input")
    void shouldReturnEmptyForEmptyInput() {
        assertThat(client.transcribe(null)).isEmpty();
        assertThat(client.transcribe(new byte[0])).isEmpty();
    }

    @Test
    @DisplayName("Should throw WhisperTranscriptionException on REST error")
    void shouldThrowOnRestError() {
        // Given
        when(restTemplate.postForObject(any(String.class), any(HttpEntity.class), eq(WhisperTranscriptionResponse.class)))
                .thenThrow(new RestClientException("Connection refused"));

        // When / Then
        assertThatThrownBy(() -> client.transcribe(new byte[]{1, 2, 3}))
                .isInstanceOf(WhisperRestClient.WhisperTranscriptionException.class)
                .hasMessageContaining("Connection refused");
    }
}
