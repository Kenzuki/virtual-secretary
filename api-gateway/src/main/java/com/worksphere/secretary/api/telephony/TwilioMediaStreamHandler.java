package com.worksphere.secretary.api.telephony;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.application.CallService;
import com.worksphere.secretary.telephony.application.MediaStreamService;
import com.worksphere.secretary.telephony.domain.model.AudioChunk;
import com.worksphere.secretary.telephony.domain.model.Call;
import com.worksphere.secretary.telephony.domain.model.MediaStreamSession;
import com.worksphere.secretary.telephony.domain.model.StreamMetadata;
import com.worksphere.secretary.telephony.domain.model.TwilioCallSid;
import com.worksphere.secretary.telephony.infrastructure.security.MediaStreamTokenService;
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

import jakarta.annotation.PostConstruct;

import java.io.IOException;
import java.util.Map;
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
    private final MediaStreamTokenService mediaStreamTokenService;
    private final ConcurrentHashMap<String, WebSocketSession> activeWebSockets = new ConcurrentHashMap<>();

    public TwilioMediaStreamHandler(
            MediaStreamService mediaStreamService,
            CallService callService,
            ObjectMapper objectMapper,
            MediaStreamTokenService mediaStreamTokenService) {
        this.mediaStreamService = mediaStreamService;
        this.callService = callService;
        this.objectMapper = objectMapper;
        this.mediaStreamTokenService = mediaStreamTokenService;
    }

    @PostConstruct
    void init() {
        // Register mark sender callback so the telephony module can send marks through WebSocket
        mediaStreamService.setMarkSender(this::sendMark);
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
                case "mark" -> handleMarkEvent(json);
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
                    Result<Void> result = mediaStreamService.handleStop(streamSid);
                    if (result.isFailure()) {
                        logger.warn("Failed to stop stream {} on connection close: {}", streamSid, result.getError().orElse("Unknown"));
                    }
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
                    Result<Void> result = mediaStreamService.handleError(streamSid, exception.getMessage());
                    if (result.isFailure()) {
                        logger.warn("Failed to handle error for stream {}: {}", streamSid, result.getError().orElse("Unknown"));
                    }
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

            // Validate stream authentication token before accepting connection
            Map<String, Object> customParameters = objectMapper.convertValue(
                    start.path("customParameters"), new TypeReference<>() {});
            String token = customParameters != null ? (String) customParameters.get("token") : null;

            if (!mediaStreamTokenService.validateStreamToken(token, twilioCallSid)) {
                logger.warn("Rejected WebSocket stream: invalid token for callSid={}", twilioCallSid);
                try {
                    session.close(new CloseStatus(1008, "Invalid stream authentication token"));
                } catch (IOException e) {
                    logger.error("Failed to close unauthenticated WebSocket session", e);
                }
                return;
            }

            // Find the associated call
            Optional<Call> callOpt = callService.getCallByTwilioSid(
                    TwilioCallSid.of(twilioCallSid)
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

            StreamMetadata metadata = new StreamMetadata(codec, sampleRate, track, customParameters);

            // Create stream session
            MediaStreamSession streamSession = mediaStreamService.handleConnected(
                    streamSid, call.getId(), twilioCallSid);

            // Activate the stream with metadata
            Result<Void> startResult = mediaStreamService.handleStart(streamSid, metadata);
            if (startResult.isFailure()) {
                logger.warn("Failed to start stream {}: {}", streamSid, startResult.getError().orElse("Unknown"));
            }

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
        String streamSid = json.get("streamSid").asText();
        JsonNode media = json.get("media");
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
        String streamSid = json.get("streamSid").asText();

        MDC.put("streamSid", streamSid);

        try {
            logger.info("Stream stopping");
            activeWebSockets.remove(streamSid);
            Result<Void> result = mediaStreamService.handleStop(streamSid);
            if (result.isFailure()) {
                logger.warn("Failed to stop stream {}: {}", streamSid, result.getError().orElse("Unknown"));
            }
        } finally {
            MDC.clear();
        }
    }

    /**
     * Handles the 'mark' event from Twilio.
     * Twilio sends this when all audio before the mark has been played to the caller.
     */
    private void handleMarkEvent(JsonNode json) {
        String streamSid = json.get("streamSid").asText();
        JsonNode mark = json.get("mark");
        String markName = mark.get("name").asText();

        logger.debug("Mark received: stream={}, name={}", streamSid, markName);
        mediaStreamService.handleMark(markName);

        // Check if this stream is pending termination after the mark
        if (mediaStreamService.isPendingTermination(streamSid)) {
            logger.info("Stream {} pending termination after mark, closing WebSocket", streamSid);
            WebSocketSession session = activeWebSockets.remove(streamSid);
            if (session != null && session.isOpen()) {
                try {
                    session.close(CloseStatus.NORMAL);
                } catch (IOException e) {
                    logger.error("Error closing WebSocket for stream {}", streamSid, e);
                }
            }
            Result<Void> stopResult = mediaStreamService.handleStop(streamSid);
            if (stopResult.isFailure()) {
                logger.warn("Failed to stop stream {} after mark: {}", streamSid, stopResult.getError().orElse("Unknown"));
            }
        }
    }

    /**
     * Maximum number of audio chunks to drain per stream per 20ms tick.
     * Reduces latency for cached TTS responses while preventing excessive sends.
     */
    private static final int MAX_CHUNKS_PER_TICK = 10;

    /**
     * Scheduled task to send outgoing audio to Twilio.
     * Runs every 20ms (50 Hz) to maintain real-time audio flow.
     * Drains up to MAX_CHUNKS_PER_TICK chunks per stream per tick.
     */
    @Scheduled(fixedRate = 20)
    public void sendOutgoingAudio() {
        for (var entry : activeWebSockets.entrySet()) {
            String streamSid = entry.getKey();
            WebSocketSession webSocketSession = entry.getValue();

            if (!webSocketSession.isOpen()) {
                continue;
            }

            // Drain multiple chunks per tick to reduce latency for cached responses
            int chunksSent = 0;
            Optional<AudioChunk> chunkOpt;

            while (chunksSent < MAX_CHUNKS_PER_TICK &&
                    (chunkOpt = mediaStreamService.pollOutgoingAudio(streamSid)).isPresent()) {

                AudioChunk chunk = chunkOpt.get();

                try {
                    String mediaMessage = buildMediaMessage(streamSid, chunk);
                    webSocketSession.sendMessage(new TextMessage(mediaMessage));
                    mediaStreamService.recordSentChunk(streamSid);
                    chunksSent++;
                } catch (IOException e) {
                    logger.error("Error sending outgoing audio to stream {}", streamSid, e);
                    break;
                }
            }

            if (chunksSent > 0) {
                logger.debug("Sent {} outgoing audio chunks for stream {}", chunksSent, streamSid);
            }

            // If no more audio and stream is pending termination, close it
            if (chunksSent == 0 && mediaStreamService.isPendingTermination(streamSid)) {
                logger.info("Stream {} buffer drained and pending termination, closing WebSocket", streamSid);
                activeWebSockets.remove(streamSid);
                if (webSocketSession.isOpen()) {
                    try {
                        webSocketSession.close(CloseStatus.NORMAL);
                    } catch (IOException e) {
                        logger.error("Error closing WebSocket for stream {}", streamSid, e);
                    }
                }
                Result<Void> drainStopResult = mediaStreamService.handleStop(streamSid);
                if (drainStopResult.isFailure()) {
                    logger.warn("Failed to stop stream {} after buffer drain: {}", streamSid, drainStopResult.getError().orElse("Unknown"));
                }
            }
        }
    }

    /**
     * Sends a mark message to Twilio for a given stream.
     * When Twilio finishes playing all preceding audio, it sends back a mark event.
     *
     * @param streamSid Stream SID
     * @param markName  Unique mark name
     */
    public void sendMark(String streamSid, String markName) {
        WebSocketSession session = activeWebSockets.get(streamSid);
        if (session == null || !session.isOpen()) {
            logger.warn("Cannot send mark: no active WebSocket for stream {}", streamSid);
            return;
        }

        try {
            String markMessage = buildMarkMessage(streamSid, markName);
            session.sendMessage(new TextMessage(markMessage));
            logger.debug("Sent mark to stream {}: {}", streamSid, markName);
        } catch (IOException e) {
            logger.error("Error sending mark to stream {}", streamSid, e);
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

    /**
     * Builds a Twilio mark message JSON.
     */
    private String buildMarkMessage(String streamSid, String markName) {
        return String.format("""
                {
                    "event": "mark",
                    "streamSid": "%s",
                    "mark": {
                        "name": "%s"
                    }
                }
                """, streamSid, markName);
    }
}
