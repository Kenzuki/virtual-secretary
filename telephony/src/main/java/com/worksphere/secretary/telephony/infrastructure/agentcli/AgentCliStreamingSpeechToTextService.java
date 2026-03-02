package com.worksphere.secretary.telephony.infrastructure.agentcli;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.config.AgentCliSTTProperties;
import com.worksphere.secretary.telephony.domain.model.AudioChunk;
import com.worksphere.secretary.telephony.domain.model.TranscriptSegment;
import com.worksphere.secretary.telephony.domain.service.SpeechToTextService;
import com.worksphere.secretary.telephony.infrastructure.whisper.MulawToWavConverter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.annotation.PreDestroy;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Speech-to-Text service backed by agent-cli's WebSocket streaming endpoint
 * ({@code /v1/audio/transcriptions/stream}). Eliminates client-side silence detection
 * — the server handles utterance segmentation.
 *
 * <p>Audio flow: mu-law 8kHz → PCM16 16kHz (no WAV header) → binary WS frames → JSON transcript responses.
 */
public class AgentCliStreamingSpeechToTextService implements SpeechToTextService {

    private static final Logger logger = LoggerFactory.getLogger(AgentCliStreamingSpeechToTextService.class);

    // --- Nested types ---

    /**
     * Abstraction over the JDK WebSocket builder — enables test injection without starting a real server.
     */
    @FunctionalInterface
    interface WebSocketFactory {
        CompletableFuture<WebSocket> connect(URI uri, WebSocket.Listener listener);
    }

    /**
     * DTO mapped from agent-cli JSON transcript messages.
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record AgentCliTranscriptMessage(
            @JsonProperty("type")     String type,
            @JsonProperty("text")     String text,
            @JsonProperty("is_final") boolean isFinal,
            @JsonProperty("language") String language,
            @JsonProperty("duration") Double duration
    ) {}

    // --- Fields ---

    private final AgentCliSTTProperties props;
    private final MulawToWavConverter converter;
    private final ObjectMapper objectMapper;
    private final WebSocketFactory wsFactory;
    private final ConcurrentHashMap<String, StreamSession> sessions = new ConcurrentHashMap<>();
    /** Non-null only when Spring constructs the service; null when test factory is injected. */
    private final HttpClient httpClient;

    // --- Constructors ---

    /** Spring-managed constructor. Owns an {@link HttpClient} that is shut down on bean destruction. */
    public AgentCliStreamingSpeechToTextService(
            AgentCliSTTProperties props,
            MulawToWavConverter converter,
            ObjectMapper objectMapper) {
        this.props = props;
        this.converter = converter;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(props.connectTimeout())
                .build();
        this.wsFactory = (uri, listener) -> httpClient.newWebSocketBuilder().buildAsync(uri, listener);
    }

    /** Package-private constructor for unit tests — allows injecting a mock WebSocketFactory. */
    AgentCliStreamingSpeechToTextService(
            AgentCliSTTProperties props,
            MulawToWavConverter converter,
            ObjectMapper objectMapper,
            WebSocketFactory wsFactory) {
        this.props = props;
        this.converter = converter;
        this.objectMapper = objectMapper;
        this.httpClient = null;
        this.wsFactory = wsFactory;
    }

    @PreDestroy
    public void close() {
        if (httpClient != null) {
            httpClient.close();
        }
    }

    // --- SpeechToTextService ---

    @Override
    public Result<Void> startSession(String streamSid, UUID callId) {
        logger.info("Starting agent-cli STT session for stream={}, callId={}", streamSid, callId);
        try {
            URI uri = URI.create(props.buildWebSocketUrl());
            StreamSession session = new StreamSession(callId);

            session.webSocket = wsFactory.connect(uri, new AgentCliWebSocketListener(session))
                    .get(props.connectTimeout().toMillis(), TimeUnit.MILLISECONDS);
            sessions.put(streamSid, session);

            logger.debug("agent-cli WS connected for stream={}", streamSid);
            return Result.success(null);

        } catch (Exception e) {
            logger.error("Failed to start agent-cli session for stream={}", streamSid, e);
            return Result.failure("Failed to start agent-cli STT session: " + e.getMessage(), e);
        }
    }

    @Override
    public void onTranscriptSegment(String streamSid, Consumer<TranscriptSegment> callback) {
        StreamSession session = sessions.get(streamSid);
        if (session == null) {
            logger.warn("Cannot register callback: no session for stream={}", streamSid);
            return;
        }
        session.callback = callback;
    }

    @Override
    public Result<Void> processAudioChunk(AudioChunk chunk) {
        StreamSession session = sessions.get(chunk.streamSid());
        if (session == null) {
            logger.warn("No active session for stream={}, skipping audio chunk", chunk.streamSid());
            return Result.failure("No active agent-cli STT session for stream: " + chunk.streamSid());
        }
        try {
            byte[] pcm16 = converter.mulawToPcm16(chunk.audioData());
            session.webSocket.sendBinary(ByteBuffer.wrap(pcm16), true);
            return Result.success(null);
        } catch (Exception e) {
            logger.error("Error sending audio to agent-cli for stream={}", chunk.streamSid(), e);
            return Result.failure("Failed to send audio chunk: " + e.getMessage(), e);
        }
    }

    @Override
    public Result<String> stopSession(String streamSid) {
        logger.info("Stopping agent-cli STT session for stream={}", streamSid);
        StreamSession session = sessions.remove(streamSid);
        if (session == null) {
            return Result.success("");
        }
        try {
            if (session.closeSent.compareAndSet(false, true)) {
                session.webSocket.sendClose(WebSocket.NORMAL_CLOSURE, "done");
            }
            boolean drained = session.drainLatch.await(
                    props.stopDrainTimeout().toMillis(), TimeUnit.MILLISECONDS);
            if (!drained) {
                logger.warn("Drain timeout for stream={}, returning partial transcript", streamSid);
            }
            String transcript;
            synchronized (session.transcript) {
                transcript = session.transcript.toString().trim();
            }
            logger.info("agent-cli session stopped for stream={}. Transcript: {} chars",
                    streamSid, transcript.length());
            return Result.success(transcript);

        } catch (Exception e) {
            logger.error("Error stopping agent-cli session for stream={}", streamSid, e);
            return Result.failure("Failed to stop STT session: " + e.getMessage(), e);
        }
    }

    // --- Inner classes ---

    static class StreamSession {
        final UUID callId;
        volatile WebSocket webSocket;
        volatile Consumer<TranscriptSegment> callback;
        final StringBuilder transcript = new StringBuilder();
        final AtomicLong sequenceCounter = new AtomicLong(0);
        final CountDownLatch drainLatch = new CountDownLatch(1);
        final AtomicBoolean closeSent = new AtomicBoolean(false);

        StreamSession(UUID callId) {
            this.callId = callId;
        }
    }

    private class AgentCliWebSocketListener implements WebSocket.Listener {

        private final StreamSession session;
        private final StringBuilder fragmentBuffer = new StringBuilder();

        AgentCliWebSocketListener(StreamSession session) {
            this.session = session;
        }

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            fragmentBuffer.append(data);
            if (last) {
                String message = fragmentBuffer.toString();
                fragmentBuffer.setLength(0);
                handleTranscriptMessage(message);
            }
            webSocket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
            logger.debug("agent-cli WS closed: status={}, reason={}", statusCode, reason);
            session.drainLatch.countDown();
            return null;
        }

        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            logger.error("agent-cli WS error", error);
            session.drainLatch.countDown();
        }

        private void handleTranscriptMessage(String json) {
            try {
                AgentCliTranscriptMessage msg = objectMapper.readValue(json, AgentCliTranscriptMessage.class);
                String text = msg.text() != null ? msg.text() : "";
                long seq = session.sequenceCounter.incrementAndGet();

                if (msg.isFinal()) {
                    if (!text.isBlank()) {
                        synchronized (session.transcript) {
                            session.transcript.append(text).append(" ");
                        }
                    }
                    Consumer<TranscriptSegment> cb = session.callback;
                    if (cb != null) {
                        cb.accept(TranscriptSegment.finalSegment(text, 1.0, seq));
                    }
                } else {
                    Consumer<TranscriptSegment> cb = session.callback;
                    if (cb != null) {
                        cb.accept(TranscriptSegment.interimSegment(text, 0.5, seq));
                    }
                }
            } catch (Exception e) {
                logger.error("Failed to parse agent-cli transcript message: {}", json, e);
            }
        }
    }
}
