package com.worksphere.secretary.telephony.infrastructure.piper;

import com.worksphere.secretary.telephony.config.PiperTTSProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

/**
 * HTTP client for Piper TTS server.
 * Sends text to Piper and receives WAV audio bytes.
 */
public class PiperRestClient {

    private static final Logger logger = LoggerFactory.getLogger(PiperRestClient.class);

    private final RestTemplate restTemplate;
    private final PiperTTSProperties properties;

    public PiperRestClient(RestTemplate restTemplate, PiperTTSProperties properties) {
        this.restTemplate = restTemplate;
        this.properties = properties;
    }

    /**
     * Synthesizes text to WAV audio using Piper TTS.
     *
     * @param text    the text to synthesize
     * @param voiceId the Piper voice model to use (e.g., "pl_PL-darkman-medium")
     * @return WAV audio bytes
     * @throws PiperSynthesisException if synthesis fails
     */
    public byte[] synthesize(String text, String voiceId) {
        String url = properties.baseUrl() + "/api/tts?voice=" + voiceId;

        logger.debug("Sending TTS request to Piper: url={}, textLength={}", url, text.length());

        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.TEXT_PLAIN);

            HttpEntity<String> request = new HttpEntity<>(text, headers);

            ResponseEntity<byte[]> response = restTemplate.exchange(
                    url, HttpMethod.POST, request, byte[].class);

            if (response.getBody() == null || response.getBody().length == 0) {
                throw new PiperSynthesisException("Empty response from Piper TTS");
            }

            logger.debug("Received {} bytes from Piper TTS", response.getBody().length);
            return response.getBody();

        } catch (RestClientException e) {
            throw new PiperSynthesisException("Piper TTS request failed: " + e.getMessage(), e);
        }
    }

    public static class PiperSynthesisException extends RuntimeException {
        public PiperSynthesisException(String message) {
            super(message);
        }

        public PiperSynthesisException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
