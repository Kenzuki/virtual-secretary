package com.worksphere.secretary.telephony.infrastructure.elevenlabs;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.worksphere.secretary.telephony.config.ElevenLabsProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;

/**
 * REST client for ElevenLabs TTS API.
 * Used as a fallback when WebSocket connection fails or circuit breaker is open.
 * Provides synchronous text-to-speech synthesis.
 */
@Component
public class ElevenLabsRestClient {

    private static final Logger logger = LoggerFactory.getLogger(ElevenLabsRestClient.class);
    private static final String BASE_URL = "https://api.elevenlabs.io/v1/text-to-speech";

    private final RestTemplate restTemplate;
    private final ElevenLabsProperties properties;
    private final ObjectMapper objectMapper;

    public ElevenLabsRestClient(
            RestTemplate restTemplate,
            ElevenLabsProperties properties,
            ObjectMapper objectMapper
    ) {
        this.restTemplate = restTemplate;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    /**
     * Synthesizes text to speech using the synchronous REST API.
     *
     * @param text          Text to synthesize
     * @param voiceId       Voice ID to use
     * @param voiceSettings Voice settings
     * @return Audio data in mulaw 8kHz format, or null if synthesis failed
     */
    public byte[] synthesize(
            String text,
            String voiceId,
            ElevenLabsProperties.VoiceSettings voiceSettings
    ) {
        if (text == null || text.isBlank()) {
            logger.warn("Cannot synthesize null or empty text");
            return null;
        }

        try {
            String url = String.format("%s/%s?output_format=ulaw_8000", BASE_URL, voiceId);

            HttpHeaders headers = new HttpHeaders();
            headers.set("xi-api-key", properties.apiKey());
            headers.setContentType(MediaType.APPLICATION_JSON);

            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("text", text);
            requestBody.put("model_id", properties.model());

            Map<String, Object> settings = new HashMap<>();
            settings.put("stability", voiceSettings.stability());
            settings.put("similarity_boost", voiceSettings.similarityBoost());
            requestBody.put("voice_settings", settings);

            String jsonBody = objectMapper.writeValueAsString(requestBody);
            HttpEntity<String> entity = new HttpEntity<>(jsonBody, headers);

            logger.debug("Sending REST TTS request: voiceId={}, textLength={}", voiceId, text.length());

            ResponseEntity<byte[]> response = restTemplate.exchange(
                    url,
                    HttpMethod.POST,
                    entity,
                    byte[].class
            );

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                logger.info("REST TTS synthesis successful: voiceId={}, audioBytes={}",
                        voiceId, response.getBody().length);
                return response.getBody();
            } else {
                logger.error("REST TTS synthesis failed: voiceId={}, status={}",
                        voiceId, response.getStatusCode());
                return null;
            }

        } catch (RestClientException e) {
            logger.error("REST TTS request failed: voiceId={}, error={}", voiceId, e.getMessage(), e);
            return null;
        } catch (Exception e) {
            logger.error("Unexpected error during REST TTS synthesis: voiceId={}", voiceId, e);
            return null;
        }
    }
}
