package com.worksphere.secretary.telephony.infrastructure.deepgram;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.worksphere.secretary.telephony.config.DeepgramProperties;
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
import java.nio.ByteBuffer;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * WebSocket client for Deepgram Streaming API.
 * Manages multiple concurrent connections (one per stream session).
 */
public class DeepgramWebSocketClient {

    private static final Logger logger = LoggerFactory.getLogger(DeepgramWebSocketClient.class);

    private final WebSocketClient webSocketClient;
    private final DeepgramProperties properties;
    private final ObjectMapper objectMapper;

    // Per-stream state
    private final ConcurrentHashMap<String, WebSocketSession> sessions = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Consumer<DeepgramTranscriptResponse>> callbacks = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Long> sequenceCounters = new ConcurrentHashMap<>();

    public DeepgramWebSocketClient(
            WebSocketClient webSocketClient,
            DeepgramProperties properties,
            ObjectMapper objectMapper
    ) {
        this.webSocketClient = webSocketClient;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    /**
     * Establishes WebSocket connection to Deepgram for a stream.
     *
     * @param streamSid Twilio stream SID
     * @return CompletableFuture that completes when connection is established
     */
    public CompletableFuture<Void> connect(String streamSid) {
        logger.info("Connecting to Deepgram for stream={}", streamSid);

        CompletableFuture<Void> future = new CompletableFuture<>();

        try {
            URI wsUri = URI.create(properties.buildWebSocketUrl());
            WebSocketHttpHeaders headers = new WebSocketHttpHeaders();
            headers.add("Authorization", "Token " + properties.apiKey());

            DeepgramWebSocketHandler handler = new DeepgramWebSocketHandler(streamSid, future);

            webSocketClient.execute(handler, headers, wsUri)
                    .thenAccept(session -> {
                        sessions.put(streamSid, session);
                        sequenceCounters.put(streamSid, 0L);
                        logger.info("Deepgram connection established for stream={}", streamSid);
                        future.complete(null);
                    })
                    .exceptionally(ex -> {
                        logger.error("Failed to connect to Deepgram for stream={}", streamSid, ex);
                        future.completeExceptionally(ex);
                        return null;
                    });

        } catch (Exception e) {
            logger.error("Error initiating Deepgram connection for stream={}", streamSid, e);
            future.completeExceptionally(e);
        }

        return future;
    }

    /**
     * Sends audio data to Deepgram.
     *
     * @param streamSid Twilio stream SID
     * @param audioData Raw audio bytes (mulaw, 8kHz)
     */
    public void sendAudio(String streamSid, byte[] audioData) {
        WebSocketSession session = sessions.get(streamSid);
        if (session == null || !session.isOpen()) {
            logger.warn("Cannot send audio: no active Deepgram session for stream={}", streamSid);
            return;
        }

        try {
            BinaryMessage message = new BinaryMessage(ByteBuffer.wrap(audioData));
            session.sendMessage(message);

            long seq = sequenceCounters.compute(streamSid, (_, v) -> (v == null ? 0 : v) + 1);
            if (seq % 100 == 0) {
                logger.trace("Sent audio chunk to Deepgram: stream={}, seq={}, bytes={}",
                        streamSid, seq, audioData.length);
            }
        } catch (IOException e) {
            logger.error("Failed to send audio to Deepgram for stream={}", streamSid, e);
        }
    }

    /**
     * Registers a callback to be invoked when transcript is received.
     *
     * @param streamSid Twilio stream SID
     * @param callback  Callback to invoke with transcript responses
     */
    public void onTranscript(String streamSid, Consumer<DeepgramTranscriptResponse> callback) {
        callbacks.put(streamSid, callback);
    }

    /**
     * Disconnects from Deepgram and cleans up resources.
     *
     * @param streamSid Twilio stream SID
     */
    public void disconnect(String streamSid) {
        logger.info("Disconnecting from Deepgram for stream={}", streamSid);
        WebSocketSession session = sessions.get(streamSid);
        cleanupSession(streamSid);
        if (session != null && session.isOpen()) {
            try {
                // Send close frame as per Deepgram protocol
                session.sendMessage(new TextMessage("{\"type\":\"CloseStream\"}"));
                session.close(CloseStatus.NORMAL);
            } catch (IOException e) {
                logger.warn("Error closing Deepgram session for stream={}", streamSid, e);
            }
        }
    }

    private void cleanupSession(String streamSid) {
        sessions.remove(streamSid);
        callbacks.remove(streamSid);
        sequenceCounters.remove(streamSid);
    }

    /**
     * WebSocket handler for Deepgram streaming protocol.
     */
    private class DeepgramWebSocketHandler extends AbstractWebSocketHandler {

        private final String streamSid;
        private final CompletableFuture<Void> connectionFuture;

        public DeepgramWebSocketHandler(String streamSid, CompletableFuture<Void> connectionFuture) {
            this.streamSid = streamSid;
            this.connectionFuture = connectionFuture;
        }

        @Override
        public void afterConnectionEstablished(@NonNull WebSocketSession session) {
            logger.debug("Deepgram WebSocket connected for stream={}", streamSid);
        }

        @Override
        protected void handleTextMessage(@NonNull WebSocketSession session, @NonNull TextMessage message) {
            try {
                String payload = message.getPayload();
                logger.trace("Received Deepgram response for stream={}: {}", streamSid, payload);

                DeepgramTranscriptResponse response = objectMapper.readValue(
                        payload,
                        DeepgramTranscriptResponse.class
                );

                // Only process actual transcript results
                if (response.isResults() && !response.getTranscript().isBlank()) {
                    Consumer<DeepgramTranscriptResponse> callback = callbacks.get(streamSid);
                    if (callback != null) {
                        callback.accept(response);
                    }
                }

            } catch (Exception e) {
                logger.error("Error processing Deepgram response for stream={}", streamSid, e);
            }
        }

        @Override
        public void afterConnectionClosed(@NonNull WebSocketSession session, @NonNull CloseStatus status) {
            logger.info("Deepgram WebSocket closed for stream={}: {}", streamSid, status);
            cleanupSession(streamSid);
        }

        @Override
        public void handleTransportError(@NonNull WebSocketSession session, @NonNull Throwable exception) {
            logger.error("Deepgram WebSocket transport error for stream={}", streamSid, exception);
            cleanupSession(streamSid);
            if (!connectionFuture.isDone()) {
                connectionFuture.completeExceptionally(exception);
            }
        }
    }
}
