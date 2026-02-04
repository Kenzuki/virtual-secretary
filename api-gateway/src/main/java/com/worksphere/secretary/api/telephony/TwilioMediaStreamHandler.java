package com.worksphere.secretary.api.telephony;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.worksphere.secretary.telephony.application.CallService;
import com.worksphere.secretary.telephony.application.MediaStreamService;
import com.worksphere.secretary.telephony.domain.model.AudioChunk;
import com.worksphere.secretary.telephony.domain.model.Call;
import com.worksphere.secretary.telephony.domain.model.MediaStreamSession;
import com.worksphere.secretary.telephony.domain.model.StreamMetadata;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * WebSocket handler for Twilio Media Streams protocol.
 * Handles bidirectional audio streaming over WebSocket.
 */
@Component
public class TwilioMediaStreamHandler extends TextWebSocketHandler {

    private static final Logger logger = LoggerFactory.getLogger(TwilioMediaStreamHandler.class);

    private final MediaStreamService mediaStreamService;
    private final CallService callService;
    private final ObjectMapper objectMapper;
    private final ConcurrentHashMap<String, WebSocketSession> activeWebSockets = new ConcurrentHashMap<>();

    public TwilioMediaStreamHandler(
            MediaStreamService mediaStreamService,
            CallService callService,
            ObjectMapper objectMapper) {
        this.mediaStreamService = mediaStreamService;
        this.callService = callService;
        this.objectMapper = objectMapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        logger.info("WebSocket connection established: {}", session.getId());
    }

    @Override
    protected void handleTextMessage(@NonNull WebSocketSession session, @NonNull TextMessage message) {
        try {
            JsonNode json = objectMapper.readTree(message.getPayload());
            String event = json.get("event").asText();

            switch (event) {
                case "connected" -> handleConnected(json);
                case "start" -> handleStart(session, json);
                case "media" -> handleMedia(json);
                case "stop" -> handleStop(json);
                default -> logger.debug("Unknown event: {}", event);
            }
        } catch (Exception e) {
            logger.error("Error handling WebSocket message", e);
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, @NonNull CloseStatus status) {
        logger.info("WebSocket connection closed: {} - {}", session.getId(), status);

        // Find and cleanup the stream session
        activeWebSockets.entrySet().stream()
                .filter(entry -> entry.getValue().getId().equals(session.getId()))
                .findFirst()
                .ifPresent(entry -> {
                    String streamSid = entry.getKey();
                    activeWebSockets.remove(streamSid);
                    mediaStreamService.handleStop(streamSid);
                });
    }

    @Override
    public void handleTransportError(WebSocketSession session, @NonNull Throwable exception) {
        logger.error("WebSocket transport error: {}", session.getId(), exception);

        // Find and cleanup the stream session
        activeWebSockets.entrySet().stream()
                .filter(entry -> entry.getValue().getId().equals(session.getId()))
                .findFirst()
                .ifPresent(entry -> {
                    String streamSid = entry.getKey();
                    activeWebSockets.remove(streamSid);
                    mediaStreamService.handleError(streamSid, exception.getMessage());
                });
    }

    /**
     * Handles the 'connected' event from Twilio.
     * Logs the protocol version and connection info.
     */
    private void handleConnected(JsonNode json) {
        String protocol = json.path("protocol").asText("unknown");
        String version = json.path("version").asText("unknown");
        logger.info("Twilio Media Stream connected: protocol={}, version={}", protocol, version);
    }

    /**
     * Handles the 'start' event from Twilio.
     * Extracts metadata and creates the stream session.
     */
    private void handleStart(WebSocketSession session, JsonNode json) {
        JsonNode start = json.get("start");
        String streamSid = start.get("streamSid").asText();
        String twilioCallSid = start.get("callSid").asText();

        MDC.put("streamSid", streamSid);
        MDC.put("twilioCallSid", twilioCallSid);

        try {
            logger.info("Stream starting for call {}", twilioCallSid);

            // Find the associated call
            Optional<Call> callOpt = callService.getCallByTwilioSid(
                    com.worksphere.secretary.telephony.domain.model.TwilioCallSid.of(twilioCallSid)
            );
            if (callOpt.isEmpty()) {
                logger.error("Call not found for Twilio call SID: {}", twilioCallSid);
                return;
            }

            Call call = callOpt.get();

            // Extract metadata
            JsonNode mediaFormat = start.get("mediaFormat");
            String codec = mediaFormat.path("encoding").asText();
            int sampleRate = mediaFormat.path("sampleRate").asInt();
            String track = start.path("tracks").get(0).asText();
            JsonNode customParameters = start.path("customParameters");

            StreamMetadata metadata = new StreamMetadata(codec, sampleRate, track, customParameters);

            // Create stream session
            MediaStreamSession streamSession = mediaStreamService.handleConnected(
                    streamSid, call.getId(), twilioCallSid);

            // Activate the stream with metadata
            mediaStreamService.handleStart(streamSid, metadata);

            // Register WebSocket session
            activeWebSockets.put(streamSid, session);

            logger.info("Stream session created and activated: {}", streamSession.getId());
        } finally {
            MDC.clear();
        }
    }

    /**
     * Handles the 'media' event from Twilio.
     * Decodes and buffers incoming audio data.
     */
    private void handleMedia(JsonNode json) {
        JsonNode media = json.get("media");
        String streamSid = media.get("track").asText();
        long sequenceNumber = media.get("chunk").asLong();
        String payload = media.get("payload").asText();

        MDC.put("streamSid", streamSid);

        try {
            mediaStreamService.handleMedia(streamSid, sequenceNumber, payload);
        } finally {
            MDC.clear();
        }
    }

    /**
     * Handles the 'stop' event from Twilio.
     * Cleans up the stream session.
     */
    private void handleStop(JsonNode json) {
        JsonNode stop = json.get("stop");
        String streamSid = stop.get("streamSid").asText();

        MDC.put("streamSid", streamSid);

        try {
            logger.info("Stream stopping");
            activeWebSockets.remove(streamSid);
            mediaStreamService.handleStop(streamSid);
        } finally {
            MDC.clear();
        }
    }

    /**
     * Scheduled task to send outgoing audio to Twilio.
     * Runs every 20ms (50 Hz) to maintain real-time audio flow.
     */
    @Scheduled(fixedRate = 20)
    public void sendOutgoingAudio() {
        for (var entry : activeWebSockets.entrySet()) {
            String streamSid = entry.getKey();
            WebSocketSession webSocketSession = entry.getValue();

            if (!webSocketSession.isOpen()) {
                continue;
            }

            // Poll for outgoing audio chunks
            Optional<AudioChunk> chunkOpt = mediaStreamService.pollOutgoingAudio(streamSid);

            if (chunkOpt.isEmpty()) {
                continue;
            }

            AudioChunk chunk = chunkOpt.get();

            try {
                // Build Twilio media message
                String mediaMessage = buildMediaMessage(streamSid, chunk);
                webSocketSession.sendMessage(new TextMessage(mediaMessage));

                logger.debug("Sent outgoing audio: stream={}, seq={}, size={}",
                        streamSid, chunk.sequenceNumber(), chunk.size());
            } catch (IOException e) {
                logger.error("Error sending outgoing audio to stream {}", streamSid, e);
            }
        }
    }

    /**
     * Builds a Twilio media message JSON.
     */
    private String buildMediaMessage(String streamSid, AudioChunk chunk) {
        return String.format("""
                {
                    "event": "media",
                    "streamSid": "%s",
                    "media": {
                        "payload": "%s"
                    }
                }
                """, streamSid, chunk.toBase64());
    }
}
