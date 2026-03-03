package com.worksphere.secretary.telephony.infrastructure.elevenlabs;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.worksphere.secretary.telephony.config.ElevenLabsProperties;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.WebSocketClient;
import org.springframework.web.socket.handler.AbstractWebSocketHandler;

import java.io.IOException;
import java.net.URI;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * WebSocket client for ElevenLabs Streaming API.
 * Manages multiple concurrent connections (one per stream session).
 */
public class ElevenLabsWebSocketClient {

    private static final Logger logger = LoggerFactory.getLogger(ElevenLabsWebSocketClient.class);

    private final WebSocketClient webSocketClient;
    private final ElevenLabsProperties properties;
    private final ObjectMapper objectMapper;

    // Per-stream state
    private final ConcurrentHashMap<String, WebSocketSession> sessions = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Consumer<byte[]>> audioCallbacks = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Runnable> completionCallbacks = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Long> sequenceCounters = new ConcurrentHashMap<>();

    public ElevenLabsWebSocketClient(
            WebSocketClient webSocketClient,
            ElevenLabsProperties properties,
            ObjectMapper objectMapper
    ) {
        this.webSocketClient = webSocketClient;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    /**
     * Establishes WebSocket connection to ElevenLabs for a stream.
     *
     * @param streamSid Twilio stream SID
     * @param voiceId   ElevenLabs voice ID
     * @return CompletableFuture that completes when connection is established
     */
    public CompletableFuture<Void> connect(String streamSid, String voiceId) {
        logger.info("Connecting to ElevenLabs for stream={}, voiceId={}", streamSid, voiceId);

        CompletableFuture<Void> future = new CompletableFuture<>();

        try {
            URI wsUri = URI.create(properties.buildWebSocketUrl(voiceId));
            WebSocketHttpHeaders headers = new WebSocketHttpHeaders();
            headers.add("xi-api-key", properties.apiKey());

            ElevenLabsWebSocketHandler handler = new ElevenLabsWebSocketHandler(streamSid, future);

            webSocketClient.execute(handler, headers, wsUri)
                    .thenAccept(session -> {
                        sessions.put(streamSid, session);
                        sequenceCounters.put(streamSid, 0L);
                        logger.info("ElevenLabs connection established for stream={}", streamSid);
                        future.complete(null);
                    })
                    .exceptionally(ex -> {
                        logger.error("Failed to connect to ElevenLabs for stream={}", streamSid, ex);
                        future.completeExceptionally(ex);
                        return null;
                    });

        } catch (Exception e) {
            logger.error("Error initiating ElevenLabs connection for stream={}", streamSid, e);
            future.completeExceptionally(e);
        }

        return future;
    }

    /**
     * Sends text to ElevenLabs for synthesis.
     *
     * @param streamSid     Twilio stream SID
     * @param text          Text to synthesize
     * @param voiceSettings Voice settings for synthesis
     */
    public void sendText(String streamSid, String text, ElevenLabsProperties.VoiceSettings voiceSettings) {
        WebSocketSession session = sessions.get(streamSid);
        if (session == null || !session.isOpen()) {
            logger.warn("Cannot send text: no active ElevenLabs session for stream={}", streamSid);
            return;
        }

        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("text", text);

            Map<String, Object> settings = new HashMap<>();
            settings.put("stability", voiceSettings.stability());
            settings.put("similarity_boost", voiceSettings.similarityBoost());
            payload.put("voice_settings", settings);

            String json = objectMapper.writeValueAsString(payload);
            session.sendMessage(new TextMessage(json));

            logger.debug("Sent text to ElevenLabs for stream={}: {} chars", streamSid, text.length());

        } catch (IOException e) {
            logger.error("Failed to send text to ElevenLabs for stream={}", streamSid, e);
        }
    }

    /**
     * Registers a callback to be invoked when audio chunks are received.
     *
     * @param streamSid Twilio stream SID
     * @param callback  Callback to invoke with audio data
     */
    public void onAudioChunk(String streamSid, Consumer<byte[]> callback) {
        audioCallbacks.put(streamSid, callback);
    }

    /**
     * Registers a callback to be invoked when ElevenLabs signals end-of-turn (isFinal: true).
     *
     * @param streamSid Twilio stream SID
     * @param callback  Callback to invoke when speaking is complete
     */
    public void onSpeakingComplete(String streamSid, Runnable callback) {
        completionCallbacks.put(streamSid, callback);
    }

    /**
     * Disconnects from ElevenLabs and cleans up resources.
     *
     * @param streamSid Twilio stream SID
     */
    public void disconnect(String streamSid) {
        logger.info("Disconnecting from ElevenLabs for stream={}", streamSid);
        WebSocketSession session = sessions.get(streamSid);
        cleanupSession(streamSid);
        if (session != null && session.isOpen()) {
            try {
                session.close(CloseStatus.NORMAL);
            } catch (IOException e) {
                logger.warn("Error closing ElevenLabs session for stream={}", streamSid, e);
            }
        }
    }

    private void cleanupSession(String streamSid) {
        sessions.remove(streamSid);
        audioCallbacks.remove(streamSid);
        completionCallbacks.remove(streamSid);
        sequenceCounters.remove(streamSid);
    }

    /**
     * WebSocket handler for ElevenLabs streaming protocol.
     */
    private class ElevenLabsWebSocketHandler extends AbstractWebSocketHandler {

        private final String streamSid;
        private final CompletableFuture<Void> connectionFuture;

        public ElevenLabsWebSocketHandler(String streamSid, CompletableFuture<Void> connectionFuture) {
            this.streamSid = streamSid;
            this.connectionFuture = connectionFuture;
        }

        @Override
        public void afterConnectionEstablished(@NonNull WebSocketSession session) {
            logger.debug("ElevenLabs WebSocket connected for stream={}", streamSid);
        }

        @Override
        protected void handleBinaryMessage(@NonNull WebSocketSession session, @NonNull BinaryMessage message) {
            try {
                byte[] audioData = message.getPayload().array();

                long seq = sequenceCounters.compute(streamSid, (_, v) -> (v == null ? 0 : v) + 1);
                if (seq % 100 == 0) {
                    logger.trace("Received audio chunk from ElevenLabs: stream={}, seq={}, bytes={}",
                            streamSid, seq, audioData.length);
                }

                Consumer<byte[]> callback = audioCallbacks.get(streamSid);
                if (callback != null) {
                    callback.accept(audioData);
                }

            } catch (Exception e) {
                logger.error("Error processing audio from ElevenLabs for stream={}", streamSid, e);
            }
        }

        @Override
        protected void handleTextMessage(@NonNull WebSocketSession session, @NonNull TextMessage message) {
            try {
                String payload = message.getPayload();
                logger.debug("Received ElevenLabs metadata for stream={}: {}", streamSid, payload);

                // Parse metadata/error messages
                @SuppressWarnings("unchecked")
                Map<String, Object> response = objectMapper.readValue(payload, Map.class);

                // Handle flush signals or error messages
                if (response.containsKey("error")) {
                    logger.error("ElevenLabs error for stream={}: {}", streamSid, response.get("error"));
                }

                // ElevenLabs signals end-of-turn with isFinal: true
                if (Boolean.TRUE.equals(response.get("isFinal"))) {
                    logger.debug("ElevenLabs signalled end-of-turn for stream={}", streamSid);
                    Runnable cb = completionCallbacks.get(streamSid);
                    if (cb != null) {
                        cb.run();
                    }
                }

            } catch (Exception e) {
                logger.error("Error processing ElevenLabs metadata for stream={}", streamSid, e);
            }
        }

        @Override
        public void afterConnectionClosed(@NonNull WebSocketSession session, @NonNull CloseStatus status) {
            logger.info("ElevenLabs WebSocket closed for stream={}: {}", streamSid, status);
            cleanupSession(streamSid);
        }

        @Override
        public void handleTransportError(@NonNull WebSocketSession session, @NonNull Throwable exception) {
            logger.error("ElevenLabs WebSocket transport error for stream={}", streamSid, exception);
            cleanupSession(streamSid);
            if (!connectionFuture.isDone()) {
                connectionFuture.completeExceptionally(exception);
            }
        }
    }
}
