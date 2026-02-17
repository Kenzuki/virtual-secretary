package com.worksphere.secretary.telephony.infrastructure.whisper;

import com.worksphere.secretary.telephony.config.WhisperSTTProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

/**
 * REST client for Speaches (faster-whisper-server) OpenAI-compatible transcription API.
 * Sends WAV audio to POST /v1/audio/transcriptions and returns transcribed text.
 */
public class WhisperRestClient {

    private static final Logger logger = LoggerFactory.getLogger(WhisperRestClient.class);

    private final RestTemplate restTemplate;
    private final WhisperSTTProperties properties;

    public WhisperRestClient(RestTemplate restTemplate, WhisperSTTProperties properties) {
        this.restTemplate = restTemplate;
        this.properties = properties;
    }

    /**
     * Transcribes WAV audio bytes using the Speaches API.
     *
     * @param wavBytes WAV file bytes (with header)
     * @return transcribed text, or empty string if no speech detected
     * @throws WhisperTranscriptionException if the API call fails
     */
    public String transcribe(byte[] wavBytes) {
        if (wavBytes == null || wavBytes.length == 0) {
            return "";
        }

        try {
            String url = properties.baseUrl() + "/v1/audio/transcriptions";

            // Build multipart request
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.MULTIPART_FORM_DATA);

            MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
            body.add("file", new NamedByteArrayResource("audio.wav", wavBytes));
            body.add("model", properties.model());
            body.add("language", properties.language());

            HttpEntity<MultiValueMap<String, Object>> request = new HttpEntity<>(body, headers);

            WhisperTranscriptionResponse response = restTemplate.postForObject(
                    url, request, WhisperTranscriptionResponse.class);

            if (response == null || response.text() == null || response.text().isBlank()) {
                logger.debug("Empty transcription response from Whisper");
                return "";
            }

            logger.debug("Whisper transcription: '{}'", response.text());
            return response.text().trim();

        } catch (RestClientException e) {
            throw new WhisperTranscriptionException("Whisper transcription failed: " + e.getMessage(), e);
        }
    }

    /**
     * ByteArrayResource with a filename (required for multipart file uploads).
     */
    private static class NamedByteArrayResource extends ByteArrayResource {
        private final String filename;

        public NamedByteArrayResource(String filename, byte[] byteArray) {
            super(byteArray);
            this.filename = filename;
        }

        @Override
        public String getFilename() {
            return filename;
        }
    }

    public static class WhisperTranscriptionException extends RuntimeException {
        public WhisperTranscriptionException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
